package com.stagepass.booking.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stagepass.booking.client.CatalogClient;
import com.stagepass.booking.domain.*;
import com.stagepass.booking.dto.BookingDtos.*;
import com.stagepass.booking.locking.SeatLockService;
import com.stagepass.booking.repository.BookingRepository;
import com.stagepass.booking.repository.OutboxEventRepository;
import com.stagepass.booking.repository.PaymentRepository;
import com.stagepass.common.events.BookingCancelledEvent;
import com.stagepass.common.events.BookingConfirmedEvent;
import com.stagepass.common.exception.BadRequestException;
import com.stagepass.common.exception.ConflictException;
import com.stagepass.common.exception.ForbiddenException;
import com.stagepass.common.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    public static final String TOPIC_BOOKING_CONFIRMED = "stagepass.booking.confirmed";
    public static final String TOPIC_BOOKING_CANCELLED = "stagepass.booking.cancelled";

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final SeatLockService seatLockService;
    private final CatalogClient catalogClient;
    private final ObjectMapper objectMapper;
    private final Duration seatHoldTtl;

    public BookingService(BookingRepository bookingRepository,
                          PaymentRepository paymentRepository,
                          OutboxEventRepository outboxEventRepository,
                          SeatLockService seatLockService,
                          CatalogClient catalogClient,
                          ObjectMapper objectMapper,
                          @Value("${stagepass.booking.hold-ttl-seconds:600}") long holdTtlSeconds) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.seatLockService = seatLockService;
        this.catalogClient = catalogClient;
        this.objectMapper = objectMapper;
        this.seatHoldTtl = Duration.ofSeconds(holdTtlSeconds);
    }

    @Transactional
    public BookingResponse holdSeats(Long userId, String userEmail, HoldSeatsRequest request) {
        List<Long> uniqueSeatIds = request.seatIds().stream().distinct().toList();
        CatalogClient.SeatQuote quote = catalogClient.quoteAvailableSeats(request.eventId(), uniqueSeatIds);

        String holdToken = UUID.randomUUID().toString();
        boolean acquired = seatLockService.tryAcquireLocks(request.eventId(), uniqueSeatIds, holdToken, seatHoldTtl);
        if (!acquired) {
            throw new ConflictException("SEAT_TEMPORARILY_LOCKED",
                    "One or more selected seats are currently held by another user");
        }

        try {
            Instant expiresAt = Instant.now().plus(seatHoldTtl);
            Booking booking = new Booking(
                    userId,
                    userEmail,
                    quote.eventId(),
                    quote.eventTitle(),
                    holdToken,
                    quote.totalAmount(),
                    expiresAt
            );
            for (CatalogClient.QuotedSeat seat : quote.seats()) {
                booking.addSeat(seat.id(), seat.price());
            }
            booking = bookingRepository.save(booking);
            return toResponse(booking);
        } catch (RuntimeException ex) {
            // Release locks immediately if DB persistence fails to prevent orphaned holds.
            seatLockService.releaseLocks(request.eventId(), uniqueSeatIds, holdToken);
            throw ex;
        }
    }

    @Transactional
    public CheckoutResponse initiateCheckout(Long userId, Long bookingId, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BadRequestException("MISSING_IDEMPOTENCY_KEY", "Idempotency-Key header is required");
        }

        // Idempotent replay check: return existing payment intent if the same user retries with the same key.
        Optional<Booking> existingByKey = bookingRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
        if (existingByKey.isPresent()) {
            Booking existing = existingByKey.get();
            if (!existing.getId().equals(bookingId)) {
                throw new ConflictException("IDEMPOTENCY_KEY_CONFLICT",
                        "Idempotency-Key was already used for a different booking");
            }
            Payment existingPayment = paymentRepository.findByBookingId(existing.getId())
                    .orElseThrow(() -> new IllegalStateException("Missing payment for idempotent booking"));
            return new CheckoutResponse(existing.getId(), existingPayment.getId(),
                    existingPayment.getGatewayTxnId(), existingPayment.getAmount(),
                    existingPayment.getStatus(), existing.getStatus());
        }

        Booking booking = bookingRepository.findByIdWithSeats(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("BOOKING_NOT_FOUND", "Booking not found"));

        if (!booking.getUserId().equals(userId)) {
            throw new ForbiddenException("BOOKING_FORBIDDEN", "You do not own this booking");
        }
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            throw new ConflictException("BOOKING_NOT_PENDING",
                    "Booking cannot be checked out in status " + booking.getStatus());
        }

        List<Long> seatIds = extractSeatIds(booking);
        if (Instant.now().isAfter(booking.getExpiresAt())
                || !seatLockService.verifyLockOwnership(booking.getEventId(), seatIds, booking.getHoldToken())) {
            booking.markExpired();
            throw new ConflictException("HOLD_EXPIRED", "Your seat reservation has expired. Please select seats again");
        }

        booking.attachIdempotencyKey(idempotencyKey);
        String gatewayTxnId = "txn_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        Payment payment = paymentRepository.save(new Payment(booking.getId(), gatewayTxnId, booking.getTotalAmount()));

        return new CheckoutResponse(
                booking.getId(),
                payment.getId(),
                payment.getGatewayTxnId(),
                payment.getAmount(),
                payment.getStatus(),
                booking.getStatus()
        );
    }

    /**
     * Processes asynchronous payment gateway webhooks with Saga compensation if hold expired before settlement.
     */
    @Transactional
    public void processPaymentWebhook(PaymentWebhookRequest webhook) {
        Payment payment = paymentRepository.findByGatewayTxnId(webhook.gatewayTxnId())
                .orElseThrow(() -> new ResourceNotFoundException("PAYMENT_NOT_FOUND", "Unknown gateway transaction"));

        Booking booking = bookingRepository.findByIdWithSeats(payment.getBookingId())
                .orElseThrow(() -> new ResourceNotFoundException("BOOKING_NOT_FOUND", "Booking not found"));

        // Idempotent webhook guard
        if (payment.getStatus() == PaymentStatus.SUCCEEDED || payment.getStatus() == PaymentStatus.REFUND_INITIATED) {
            return;
        }

        List<Long> seatIds = extractSeatIds(booking);

        if (webhook.outcome() == WebhookPaymentOutcome.FAILED) {
            payment.updateStatus(PaymentStatus.FAILED);
            booking.markCancelled();
            seatLockService.releaseLocks(booking.getEventId(), seatIds, booking.getHoldToken());
            saveOutboxCancelled(booking, "PAYMENT_FAILED", java.math.BigDecimal.ZERO);
            return;
        }

        boolean holdStillValid = !Instant.now().isAfter(booking.getExpiresAt())
                && seatLockService.verifyLockOwnership(booking.getEventId(), seatIds, booking.getHoldToken());

        if (!holdStillValid) {
            // Fencing check failed: seat hold expired before payment settled -> trigger compensating refund!
            log.warn("Late payment webhook for expired bookingId={} txnId={}; initiating compensating refund",
                    booking.getId(), payment.getGatewayTxnId());
            payment.updateStatus(PaymentStatus.REFUND_INITIATED);
            booking.markExpired();
            saveOutboxCancelled(booking, "SEAT_HOLD_EXPIRED_REFUND_INITIATED", payment.getAmount());
            return;
        }

        catalogClient.confirmSeatsBooked(booking.getEventId(), seatIds);
        payment.updateStatus(PaymentStatus.SUCCEEDED);
        booking.markConfirmed();
        seatLockService.releaseLocks(booking.getEventId(), seatIds, booking.getHoldToken());
        saveOutboxConfirmed(booking, seatIds);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getUserBookings(Long userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    private void saveOutboxConfirmed(Booking booking, List<Long> seatIds) {
        String eventUid = UUID.randomUUID().toString();
        BookingConfirmedEvent payload = new BookingConfirmedEvent(
                eventUid,
                booking.getId(),
                booking.getUserId(),
                booking.getUserEmail(),
                booking.getEventId(),
                booking.getEventTitle(),
                seatIds,
                booking.getTotalAmount(),
                Instant.now()
        );
        outboxEventRepository.save(new OutboxEvent(
                eventUid,
                "Booking",
                String.valueOf(booking.getId()),
                "BOOKING_CONFIRMED",
                TOPIC_BOOKING_CONFIRMED,
                String.valueOf(booking.getEventId()),
                toJson(payload)
        ));
    }

    private void saveOutboxCancelled(Booking booking, String reason, java.math.BigDecimal refundAmount) {
        String eventUid = UUID.randomUUID().toString();
        BookingCancelledEvent payload = new BookingCancelledEvent(
                eventUid,
                booking.getId(),
                booking.getUserId(),
                booking.getUserEmail(),
                reason,
                refundAmount,
                Instant.now()
        );
        outboxEventRepository.save(new OutboxEvent(
                eventUid,
                "Booking",
                String.valueOf(booking.getId()),
                "BOOKING_CANCELLED",
                TOPIC_BOOKING_CANCELLED,
                String.valueOf(booking.getEventId()),
                toJson(payload)
        ));
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox payload", ex);
        }
    }

    private List<Long> extractSeatIds(Booking booking) {
        return booking.getSeats().stream().map(BookingSeat::getShowSeatId).toList();
    }

    private BookingResponse toResponse(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getEventId(),
                booking.getEventTitle(),
                extractSeatIds(booking),
                booking.getTotalAmount(),
                booking.getStatus(),
                booking.getExpiresAt()
        );
    }
}

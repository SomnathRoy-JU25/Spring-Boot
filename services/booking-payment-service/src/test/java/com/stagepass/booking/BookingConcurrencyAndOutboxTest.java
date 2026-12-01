package com.stagepass.booking;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stagepass.booking.client.CatalogClient;
import com.stagepass.booking.domain.*;
import com.stagepass.booking.dto.BookingDtos.*;
import com.stagepass.booking.locking.InMemorySeatLockService;
import com.stagepass.booking.repository.BookingRepository;
import com.stagepass.booking.repository.OutboxEventRepository;
import com.stagepass.booking.repository.PaymentRepository;
import com.stagepass.booking.security.HmacSignatureVerifier;
import com.stagepass.booking.service.BookingService;
import com.stagepass.common.exception.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BookingConcurrencyAndOutboxTest {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private HmacSignatureVerifier hmacVerifier;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CatalogClient catalogClient;

    @Test
    void fiftyConcurrentThreadsRacingForSameSeatYieldsExactlyOneWinner() throws Exception {
        when(catalogClient.quoteAvailableSeats(eq(1L), anyList()))
                .thenReturn(new CatalogClient.SeatQuote(
                        1L, "Live Symphony", new BigDecimal("4999.00"),
                        List.of(new CatalogClient.QuotedSeat(101L, new BigDecimal("4999.00")))
                ));

        int threadCount = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        List<Future<?>> futures = new java.util.ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            final long userId = i + 1L;
            futures.add(pool.submit(() -> {
                startGate.await();
                try {
                    bookingService.holdSeats(userId, "user" + userId + "@stagepass.dev",
                            new HoldSeatsRequest(1L, List.of(101L)));
                    successes.incrementAndGet();
                } catch (ConflictException ex) {
                    conflicts.incrementAndGet();
                }
                return null;
            }));
        }

        startGate.countDown();
        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(49);
    }

    @Test
    void idempotentCheckoutAndHmacWebhookConfirmWithOutbox() throws Exception {
        when(catalogClient.quoteAvailableSeats(eq(2L), anyList()))
                .thenReturn(new CatalogClient.SeatQuote(
                        2L, "Java Summit", new BigDecimal("3500.00"),
                        List.of(new CatalogClient.QuotedSeat(202L, new BigDecimal("3500.00")))
                ));

        BookingResponse hold = bookingService.holdSeats(10L, "dev@stagepass.dev",
                new HoldSeatsRequest(2L, List.of(202L)));

        CheckoutResponse first = bookingService.initiateCheckout(10L, hold.bookingId(), "idem-key-123");
        CheckoutResponse replay = bookingService.initiateCheckout(10L, hold.bookingId(), "idem-key-123");

        assertThat(replay.paymentId()).isEqualTo(first.paymentId());
        assertThat(replay.gatewayTxnId()).isEqualTo(first.gatewayTxnId());

        String webhookBody = objectMapper.writeValueAsString(
                new PaymentWebhookRequest(first.gatewayTxnId(), WebhookPaymentOutcome.SUCCEEDED));

        // Invalid signature rejected
        mockMvc.perform(post("/api/v1/payments/webhook")
                        .header("X-Payment-Signature", "tampered")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isUnauthorized());

        // Valid HMAC signature confirms booking, updates catalog, and writes outbox event
        String validSig = hmacVerifier.computeHexSignature(webhookBody);
        mockMvc.perform(post("/api/v1/payments/webhook")
                        .header("X-Payment-Signature", validSig)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(webhookBody))
                .andExpect(status().isOk());

        verify(catalogClient, times(1)).confirmSeatsBooked(2L, List.of(202L));
        Booking updated = bookingRepository.findById(hold.bookingId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(paymentRepository.findById(first.paymentId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(outboxEventRepository.findAll())
                .anyMatch(e -> e.getAggregateId().equals(String.valueOf(hold.bookingId()))
                        && e.getEventType().equals("BOOKING_CONFIRMED"));
    }

    @Test
    void atomicAllOrNothingInMemoryLockDoesNotPartiallyLockSeats() {
        InMemorySeatLockService lockService = new InMemorySeatLockService();
        assertThat(lockService.tryAcquireLocks(9L, List.of(1L), "owner-A", Duration.ofMinutes(5))).isTrue();
        // Attempting to lock seats [1, 2] must fail AND leave seat 2 unlocked!
        assertThat(lockService.tryAcquireLocks(9L, List.of(1L, 2L), "owner-B", Duration.ofMinutes(5))).isFalse();
        assertThat(lockService.tryAcquireLocks(9L, List.of(2L), "owner-B", Duration.ofMinutes(5))).isTrue();
    }
}

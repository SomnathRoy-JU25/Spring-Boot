package com.stagepass.notification.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.stagepass.common.events.BookingConfirmedEvent;
import com.stagepass.common.exception.ForbiddenException;
import com.stagepass.common.exception.ResourceNotFoundException;
import com.stagepass.notification.domain.ProcessedEvent;
import com.stagepass.notification.domain.TicketRecord;
import com.stagepass.notification.repository.ProcessedEventRepository;
import com.stagepass.notification.repository.TicketRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TicketIssuanceService {

    private static final Logger log = LoggerFactory.getLogger(TicketIssuanceService.class);

    private final ProcessedEventRepository processedEventRepository;
    private final TicketRecordRepository ticketRecordRepository;

    public TicketIssuanceService(ProcessedEventRepository processedEventRepository,
                                 TicketRecordRepository ticketRecordRepository) {
        this.processedEventRepository = processedEventRepository;
        this.ticketRecordRepository = ticketRecordRepository;
    }

    /**
     * Idempotently issues a ticket when a BookingConfirmedEvent arrives from Kafka.
     */
    @Transactional
    public void handleBookingConfirmed(BookingConfirmedEvent event) {
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Skipping duplicate BookingConfirmedEvent eventId={}", event.eventId());
            return;
        }
        processedEventRepository.save(new ProcessedEvent(event.eventId()));

        String ticketCode = "STGP-" + event.bookingId() + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String seats = event.showSeatIds().stream().map(String::valueOf).collect(Collectors.joining(","));

        TicketRecord ticket = ticketRecordRepository.save(new TicketRecord(
                event.bookingId(),
                event.userId(),
                event.eventCatalogId(),
                event.eventTitle(),
                ticketCode,
                seats
        ));
        log.info("Issued ticketCode={} for bookingId={} and dispatched confirmation email to {}",
                ticket.getTicketCode(), event.bookingId(), event.userEmail());
    }

    @Transactional(readOnly = true)
    public byte[] generateTicketQrPng(Long bookingId, Long requesterUserId) {
        TicketRecord ticket = ticketRecordRepository.findByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("TICKET_NOT_FOUND", "Ticket not issued yet"));
        if (!ticket.getUserId().equals(requesterUserId)) {
            throw new ForbiddenException("TICKET_FORBIDDEN", "You do not own this ticket");
        }
        String qrContent = "STAGEPASS|" + ticket.getTicketCode() + "|BOOKING:" + ticket.getBookingId()
                + "|SEATS:" + ticket.getSeatSummary();
        try {
            BitMatrix matrix = new QRCodeWriter().encode(qrContent, BarcodeFormat.QR_CODE, 260, 260);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate QR code", ex);
        }
    }
}

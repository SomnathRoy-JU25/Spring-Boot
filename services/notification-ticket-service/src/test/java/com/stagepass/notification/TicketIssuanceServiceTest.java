package com.stagepass.notification;

import com.stagepass.common.events.BookingConfirmedEvent;
import com.stagepass.notification.repository.TicketRecordRepository;
import com.stagepass.notification.service.TicketIssuanceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TicketIssuanceServiceTest {

    @Autowired
    private TicketIssuanceService ticketIssuanceService;

    @Autowired
    private TicketRecordRepository ticketRecordRepository;

    @Test
    void processesEventIdempotentlyAndGeneratesValidPngQr() {
        BookingConfirmedEvent event = new BookingConfirmedEvent(
                "evt-unique-1001",
                55L,
                7L,
                "fan@stagepass.dev",
                1L,
                "Coldplay Tribute",
                List.of(1L, 2L),
                new BigDecimal("9998.00"),
                Instant.now()
        );

        ticketIssuanceService.handleBookingConfirmed(event);
        // Replay duplicate Kafka message with same eventId
        ticketIssuanceService.handleBookingConfirmed(event);

        assertThat(ticketRecordRepository.findByBookingId(55L)).isPresent();
        assertThat(ticketRecordRepository.count()).isEqualTo(1);

        byte[] png = ticketIssuanceService.generateTicketQrPng(55L, 7L);
        // PNG magic bytes: 89 50 4E 47
        assertThat(png.length).isGreaterThan(100);
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(png[1]).isEqualTo((byte) 0x50);
        assertThat(png[2]).isEqualTo((byte) 0x4E);
        assertThat(png[3]).isEqualTo((byte) 0x47);
    }
}

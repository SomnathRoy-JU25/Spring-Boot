package com.stagepass.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stagepass.common.events.BookingCancelledEvent;
import com.stagepass.common.events.BookingConfirmedEvent;
import com.stagepass.notification.service.TicketIssuanceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "stagepass.kafka.enabled", havingValue = "true")
public class BookingEventsListener {

    private static final Logger log = LoggerFactory.getLogger(BookingEventsListener.class);

    private final TicketIssuanceService ticketIssuanceService;
    private final ObjectMapper objectMapper;

    public BookingEventsListener(TicketIssuanceService ticketIssuanceService, ObjectMapper objectMapper) {
        this.ticketIssuanceService = ticketIssuanceService;
        this.objectMapper = objectMapper;
    }

    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 2000, multiplier = 2.0),
            dltTopicSuffix = ".dlt"
    )
    @KafkaListener(topics = "stagepass.booking.confirmed", groupId = "notification-ticket-group")
    public void onBookingConfirmed(String payloadJson) throws Exception {
        BookingConfirmedEvent event = objectMapper.readValue(payloadJson, BookingConfirmedEvent.class);
        ticketIssuanceService.handleBookingConfirmed(event);
    }

    @KafkaListener(topics = "stagepass.booking.cancelled", groupId = "notification-ticket-group")
    public void onBookingCancelled(String payloadJson) throws Exception {
        BookingCancelledEvent event = objectMapper.readValue(payloadJson, BookingCancelledEvent.class);
        log.info("Notifying user={} about bookingId={} cancellation/refund: {}",
                event.userEmail(), event.bookingId(), event.reason());
    }

    @DltHandler
    public void handleDlt(String payload, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
        log.error("Message moved to DLT topic={} payload={}", topic, payload);
    }
}

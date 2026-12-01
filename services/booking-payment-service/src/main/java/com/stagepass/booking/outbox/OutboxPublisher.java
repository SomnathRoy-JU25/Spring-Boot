package com.stagepass.booking.outbox;

import com.stagepass.booking.domain.OutboxEvent;
import com.stagepass.booking.domain.OutboxStatus;
import com.stagepass.booking.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int MAX_RETRIES = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxTransport outboxTransport;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository, OutboxTransport outboxTransport) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxTransport = outboxTransport;
    }

    @Scheduled(fixedDelayString = "${stagepass.outbox.poll-interval-ms:2000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository
                .findByStatusOrderByCreatedAtAsc(OutboxStatus.NEW, PageRequest.of(0, 50));
        for (OutboxEvent event : pending) {
            try {
                outboxTransport.publish(event.getTopic(), event.getMessageKey(), event.getPayloadJson());
                event.markPublished();
            } catch (Exception ex) {
                log.warn("Outbox publish failed for eventUid={} attempt={}",
                        event.getEventUid(), event.getRetryCount() + 1, ex);
                event.incrementRetry(MAX_RETRIES);
            }
        }
    }
}

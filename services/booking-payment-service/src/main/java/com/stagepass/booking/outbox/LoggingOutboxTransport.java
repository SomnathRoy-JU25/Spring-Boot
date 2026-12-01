package com.stagepass.booking.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "stagepass.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingOutboxTransport implements OutboxTransport {

    private static final Logger log = LoggerFactory.getLogger(LoggingOutboxTransport.class);

    @Override
    public void publish(String topic, String key, String payloadJson) {
        log.info("[LOCAL-OUTBOX] topic={} key={} payload={}", topic, key, payloadJson);
    }
}

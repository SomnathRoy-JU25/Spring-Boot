package com.stagepass.booking.outbox;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "stagepass.kafka.enabled", havingValue = "true")
public class KafkaOutboxTransport implements OutboxTransport {

    private final KafkaTemplate<String, String> kafkaTemplate;

    public KafkaOutboxTransport(KafkaTemplate<String, String> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publish(String topic, String key, String payloadJson) {
        try {
            kafkaTemplate.send(topic, key, payloadJson).get(5, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException("Kafka publish failed for topic=" + topic, ex);
        }
    }
}

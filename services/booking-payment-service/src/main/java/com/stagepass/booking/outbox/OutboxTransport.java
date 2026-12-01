package com.stagepass.booking.outbox;

public interface OutboxTransport {
    void publish(String topic, String key, String payloadJson);
}

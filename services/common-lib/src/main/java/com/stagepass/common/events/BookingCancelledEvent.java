package com.stagepass.common.events;

import java.math.BigDecimal;
import java.time.Instant;

public record BookingCancelledEvent(
        String eventId,
        Long bookingId,
        Long userId,
        String userEmail,
        String reason,
        BigDecimal refundAmount,
        Instant cancelledAt
) {
}

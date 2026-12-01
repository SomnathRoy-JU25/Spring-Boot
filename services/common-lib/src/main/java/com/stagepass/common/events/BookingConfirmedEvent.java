package com.stagepass.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BookingConfirmedEvent(
        String eventId,
        Long bookingId,
        Long userId,
        String userEmail,
        Long eventCatalogId,
        String eventTitle,
        List<Long> showSeatIds,
        BigDecimal totalAmount,
        Instant confirmedAt
) {
}

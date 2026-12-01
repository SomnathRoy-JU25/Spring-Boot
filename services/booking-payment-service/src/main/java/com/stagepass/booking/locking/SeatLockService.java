package com.stagepass.booking.locking;

import java.time.Duration;
import java.util.List;

/**
 * Distributed seat-lock contract preventing concurrent double-holds before DB settlement.
 */
public interface SeatLockService {
    boolean tryAcquireLocks(Long eventId, List<Long> seatIds, String ownerToken, Duration ttl);
    boolean verifyLockOwnership(Long eventId, List<Long> seatIds, String ownerToken);
    void releaseLocks(Long eventId, List<Long> seatIds, String ownerToken);
}

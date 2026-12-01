package com.stagepass.booking.locking;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory seat lock implementation for local development and concurrency tests without Redis.
 */
@Service
@ConditionalOnProperty(name = "stagepass.locking.provider", havingValue = "local", matchIfMissing = true)
public class InMemorySeatLockService implements SeatLockService {

    private record LockEntry(String ownerToken, Instant expiresAt) {
        boolean isExpired(Instant now) {
            return now.isAfter(expiresAt);
        }
    }

    private final Map<String, LockEntry> locks = new ConcurrentHashMap<>();

    @Override
    public synchronized boolean tryAcquireLocks(Long eventId, List<Long> seatIds, String ownerToken, Duration ttl) {
        Instant now = Instant.now();
        List<String> keys = toKeys(eventId, seatIds);
        for (String key : keys) {
            LockEntry existing = locks.get(key);
            if (existing != null && !existing.isExpired(now)) {
                return false;
            }
        }
        Instant expiresAt = now.plus(ttl);
        for (String key : keys) {
            locks.put(key, new LockEntry(ownerToken, expiresAt));
        }
        return true;
    }

    @Override
    public synchronized boolean verifyLockOwnership(Long eventId, List<Long> seatIds, String ownerToken) {
        Instant now = Instant.now();
        for (String key : toKeys(eventId, seatIds)) {
            LockEntry entry = locks.get(key);
            if (entry == null || entry.isExpired(now) || !entry.ownerToken().equals(ownerToken)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public synchronized void releaseLocks(Long eventId, List<Long> seatIds, String ownerToken) {
        for (String key : toKeys(eventId, seatIds)) {
            LockEntry entry = locks.get(key);
            if (entry != null && entry.ownerToken().equals(ownerToken)) {
                locks.remove(key);
            }
        }
    }

    private List<String> toKeys(Long eventId, List<Long> seatIds) {
        return seatIds.stream().distinct().sorted().map(id -> eventId + ":" + id).toList();
    }
}

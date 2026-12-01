package com.stagepass.booking.locking;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

/**
 * Atomic all-or-nothing multi-seat distributed locking using Redis Lua scripts.
 */
@Service
@ConditionalOnProperty(name = "stagepass.locking.provider", havingValue = "redis")
public class RedisSeatLockService implements SeatLockService {

    private static final String ACQUIRE_LUA = """
            for i = 1, #KEYS do
                if redis.call('EXISTS', KEYS[i]) == 1 then
                    return 0
                end
            end
            for i = 1, #KEYS do
                redis.call('SET', KEYS[i], ARGV[1], 'PX', ARGV[2])
            end
            return 1
            """;

    private static final String VERIFY_LUA = """
            for i = 1, #KEYS do
                if redis.call('GET', KEYS[i]) ~= ARGV[1] then
                    return 0
                end
            end
            return 1
            """;

    private static final String RELEASE_LUA = """
            local released = 0
            for i = 1, #KEYS do
                if redis.call('GET', KEYS[i]) == ARGV[1] then
                    redis.call('DEL', KEYS[i])
                    released = released + 1
                end
            end
            return released
            """;

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> acquireScript = new DefaultRedisScript<>(ACQUIRE_LUA, Long.class);
    private final DefaultRedisScript<Long> verifyScript = new DefaultRedisScript<>(VERIFY_LUA, Long.class);
    private final DefaultRedisScript<Long> releaseScript = new DefaultRedisScript<>(RELEASE_LUA, Long.class);

    public RedisSeatLockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryAcquireLocks(Long eventId, List<Long> seatIds, String ownerToken, Duration ttl) {
        List<String> keys = toKeys(eventId, seatIds);
        Long result = redisTemplate.execute(acquireScript, keys, ownerToken, String.valueOf(ttl.toMillis()));
        return Long.valueOf(1L).equals(result);
    }

    @Override
    public boolean verifyLockOwnership(Long eventId, List<Long> seatIds, String ownerToken) {
        List<String> keys = toKeys(eventId, seatIds);
        Long result = redisTemplate.execute(verifyScript, keys, ownerToken);
        return Long.valueOf(1L).equals(result);
    }

    @Override
    public void releaseLocks(Long eventId, List<Long> seatIds, String ownerToken) {
        List<String> keys = toKeys(eventId, seatIds);
        redisTemplate.execute(releaseScript, keys, ownerToken);
    }

    private List<String> toKeys(Long eventId, List<Long> seatIds) {
        return seatIds.stream()
                .distinct()
                .sorted()
                .map(seatId -> "seat:lock:" + eventId + ":" + seatId)
                .toList();
    }
}

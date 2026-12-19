package com.yms.orchestrator.service;

import com.yms.orchestrator.domain.IdempotencyKey;
import com.yms.orchestrator.repository.IdempotencyKeyRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Idempotency for {@code POST /api/visits}. Redis {@code setIfAbsent} provides the
 * atomic check-and-claim; the DB row keeps the response body for durability.
 */
@Service
public class IdempotencyService {

    private static final String PENDING = "PENDING";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;
    private final IdempotencyKeyRepository idempotencyKeyRepository;

    public IdempotencyService(StringRedisTemplate redisTemplate,
                              IdempotencyKeyRepository idempotencyKeyRepository) {
        this.redisTemplate = redisTemplate;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
    }

    /**
     * Atomically claims the key. Returns {@code null} if this call claimed it and
     * the caller should proceed; otherwise returns the stored value (the response
     * body once completed, or {@code PENDING} while a concurrent request is
     * in-flight).
     */
    public String claim(String key) {
        Boolean claimed = redisTemplate.opsForValue().setIfAbsent(key, PENDING, TTL);
        if (Boolean.TRUE.equals(claimed)) {
            return null;
        }
        return redisTemplate.opsForValue().get(key);
    }

    public void complete(String key, String responseBody) {
        redisTemplate.opsForValue().set(key, responseBody, TTL);
        idempotencyKeyRepository.save(new IdempotencyKey(key, responseBody, Instant.now()));
    }

    public void release(String key) {
        redisTemplate.delete(key);
    }
}

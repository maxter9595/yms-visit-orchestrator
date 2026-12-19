package com.yms.orchestrator.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * Token-bucket rate limiting (Bucket4j + Redis): {@code capacity} requests per
 * {@code refill-duration-seconds}, keyed by JWT username (or client IP for
 * anonymous requests). Exceeding the limit returns 429 with {@code Retry-After}
 * and {@code X-RateLimit-Remaining}, and increments {@code rate_limit_rejected_total}.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final ProxyManager<String> proxyManager;
    private final Counter rejectedCounter;
    private final boolean enabled;
    private final long capacity;
    private final long refillTokens;
    private final long refillDurationSeconds;

    public RateLimitFilter(ProxyManager<String> proxyManager,
                           MeterRegistry meterRegistry,
                           @Value("${yms.rate-limit.enabled:true}") boolean enabled,
                           @Value("${yms.rate-limit.capacity:100}") long capacity,
                           @Value("${yms.rate-limit.refill-tokens:100}") long refillTokens,
                           @Value("${yms.rate-limit.refill-duration-seconds:60}") long refillDurationSeconds) {
        this.proxyManager = proxyManager;
        this.rejectedCounter = meterRegistry.counter("rate_limit_rejected_total");
        this.enabled = enabled;
        this.capacity = capacity;
        this.refillTokens = refillTokens;
        this.refillDurationSeconds = refillDurationSeconds;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = resolveKey(request);
        Bucket bucket = proxyManager.builder().build(key, () -> BucketConfiguration.builder()
                .addLimit(Bandwidth.builder()
                        .capacity(capacity)
                        .refillGreedy(refillTokens, Duration.ofSeconds(refillDurationSeconds))
                        .build())
                .build());

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
        response.setHeader("X-RateLimit-Remaining", String.valueOf(probe.getRemainingTokens()));

        if (probe.isConsumed()) {
            filterChain.doFilter(request, response);
            return;
        }

        rejectedCounter.increment();
        long retryAfterSeconds = Math.max(1, probe.getNanosToWaitForRefill() / 1_000_000_000L);
        response.setStatus(429);
        response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":429,\"error\":\"Too Many Requests\"}");
    }

    private String resolveKey(HttpServletRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null) {
            return "user:" + auth.getName();
        }
        return "ip:" + request.getRemoteAddr();
    }
}

package com.kashish.docsearch.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Per-tenant rate limiting using a Redis fixed-window counter.
 *
 * Why Redis-based and not in-memory: the service runs as N horizontally
 * scaled instances behind a load balancer. An in-memory counter (e.g.
 * Guava RateLimiter) would let a tenant get up to N x the intended quota
 * by spreading requests across instances — Redis gives one shared counter
 * all instances check against.
 *
 * Why fixed-window over sliding-window/token-bucket: fixed-window is a
 * single INCR + EXPIRE (atomic, O(1), one round trip), which matters at
 * 1000+ req/sec — a sliding-window log or token-bucket-with-refill needs
 * a Lua script or multiple round trips. Trade-off: fixed-window allows a
 * burst of up to 2x the limit at window boundaries (e.g. 100 requests in
 * the last 10ms of one window + 100 in the first 10ms of the next). That
 * trade-off is acceptable here since the limiter is a coarse abuse guard,
 * not a precise billing mechanism.
 */
@Service
public class RateLimiterService {

    private final StringRedisTemplate redisTemplate;

    @Value("${ratelimit.requests-per-window:100}")
    private long requestsPerWindow;

    @Value("${ratelimit.window-seconds:1}")
    private long windowSeconds;

    public RateLimiterService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public boolean tryConsume(String tenantId) {
        long currentWindow = System.currentTimeMillis() / (windowSeconds * 1000);
        String key = "ratelimit:" + tenantId + ":" + currentWindow;

        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            // first request in this window — set expiry so the key cleans itself up
            redisTemplate.expire(key, Duration.ofSeconds(windowSeconds + 1));
        }
        return count != null && count <= requestsPerWindow;
    }
}

package dev.glassbox.service;

import dev.glassbox.config.GlassboxProperties;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "glassbox.redis", name = "enabled", havingValue = "true")
public class RedisRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);

    private final StringRedisTemplate redisTemplate;
    private final GlassboxProperties properties;

    public RedisRateLimiter(StringRedisTemplate redisTemplate, GlassboxProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    public boolean allow(String bucket, String subject, long limit) {
        try {
            String key = properties.redis().keyPrefix() + ":rate:" + bucket + ":" + subject;
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, Duration.ofSeconds(properties.redis().rateLimitWindowSeconds()));
            }
            return count == null || count <= limit;
        } catch (Exception ex) {
            log.warn("redis_rate_limit_unavailable bucket={} subject={}", bucket, subject, ex);
            return true;
        }
    }
}

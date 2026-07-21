package dev.glassbox.service;

import dev.glassbox.config.GlassboxProperties;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "glassbox.redis", name = "enabled", havingValue = "true")
public class TokenDenylistService {

    private static final Logger log = LoggerFactory.getLogger(TokenDenylistService.class);

    private final StringRedisTemplate redisTemplate;
    private final GlassboxProperties properties;

    public TokenDenylistService(StringRedisTemplate redisTemplate, GlassboxProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    public void deny(String tokenId, Instant expiresAt) {
        Duration ttl = Duration.between(Instant.now(), expiresAt);
        if (tokenId != null && !tokenId.isBlank() && !ttl.isNegative() && !ttl.isZero()) {
            try {
                redisTemplate.opsForValue().set(key(tokenId), "1", ttl);
            } catch (RedisConnectionFailureException ex) {
                log.warn("Redis token denylist is unavailable; logout denylist entry was not written");
            }
        }
    }

    public boolean isDenied(String tokenId) {
        if (tokenId == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(key(tokenId)));
        } catch (RedisConnectionFailureException ex) {
            log.warn("Redis token denylist is unavailable; allowing JWT verification to continue");
            return false;
        }
    }

    private String key(String tokenId) {
        return properties.redis().keyPrefix() + ":jwt:deny:" + tokenId;
    }
}

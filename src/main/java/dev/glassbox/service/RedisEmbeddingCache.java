package dev.glassbox.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.config.GlassboxProperties;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(prefix = "glassbox.redis", name = "enabled", havingValue = "true")
public class RedisEmbeddingCache {

    private static final Logger log = LoggerFactory.getLogger(RedisEmbeddingCache.class);
    private static final TypeReference<List<Float>> VECTOR_TYPE = new TypeReference<>() {
    };

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final GlassboxProperties properties;

    public RedisEmbeddingCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper, GlassboxProperties properties) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public Optional<List<Float>> get(String key) {
        try {
            String value = redisTemplate.opsForValue().get(key);
            return value == null ? Optional.empty() : Optional.of(objectMapper.readValue(value, VECTOR_TYPE));
        } catch (Exception ex) {
            log.warn("redis_embedding_cache_read_failed key={}", key, ex);
            return Optional.empty();
        }
    }

    public void put(String key, List<Float> vector) {
        try {
            redisTemplate.opsForValue().set(
                    key,
                    objectMapper.writeValueAsString(vector),
                    Duration.ofMinutes(properties.redis().embeddingCacheTtlMinutes())
            );
        } catch (Exception ex) {
            log.warn("redis_embedding_cache_write_failed key={}", key, ex);
        }
    }
}

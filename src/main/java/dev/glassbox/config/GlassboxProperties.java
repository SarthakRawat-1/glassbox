package dev.glassbox.config;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "glassbox")
public record GlassboxProperties(
        Security security,
        Redis redis,
        Cors cors,
        Memory memory,
        Bedrock bedrock,
        Ollama ollama,
        Taxonomy taxonomy,
        Mcp mcp
) {
    public record Security(String jwtSecret, long tokenTtlMinutes) {
    }

    public record Redis(
            boolean enabled,
            String keyPrefix,
            long embeddingCacheTtlMinutes,
            long rateLimitWindowSeconds,
            long authLimit,
            long writeLimit,
            long readLimit
    ) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Memory(int topK, int recentTurns, int consolidationInactiveHours) {
        public Duration consolidationWindow() {
            return Duration.ofHours(consolidationInactiveHours);
        }
    }

    public record Bedrock(String embeddingModelId, int embeddingDimensions, boolean enabled, boolean chatToolsEnabled) {
    }

    public record Ollama(String baseUrl, String embeddingModel, int embeddingDimensions, boolean enabled) {
    }

    public record Taxonomy(Map<String, ServiceDefinition> services) {
    }

    public record ServiceDefinition(List<String> aliases, List<String> owners, List<String> dependencies) {
    }

    public record Mcp(String endpoint, String clusterId, String apiKey, boolean enabled) {
    }
}

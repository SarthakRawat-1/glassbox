package dev.glassbox.service;

import dev.glassbox.config.GlassboxProperties;
import java.util.Map;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.ai.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    private final GlassboxProperties properties;
    private final ObjectProvider<EmbeddingModel> embeddingModelProvider;
    private final RestClient.Builder restClientBuilder;
    private final ObjectProvider<RedisEmbeddingCache> embeddingCacheProvider;

    public EmbeddingService(
            GlassboxProperties properties,
            ObjectProvider<EmbeddingModel> embeddingModelProvider,
            RestClient.Builder restClientBuilder,
            ObjectProvider<RedisEmbeddingCache> embeddingCacheProvider
    ) {
        this.properties = properties;
        this.embeddingModelProvider = embeddingModelProvider;
        this.restClientBuilder = restClientBuilder;
        this.embeddingCacheProvider = embeddingCacheProvider;
    }

    public List<Float> embed(String text) {
        String key = cacheKey(text);
        RedisEmbeddingCache cache = embeddingCacheProvider.getIfAvailable();
        if (cache != null) {
            var cached = cache.get(key);
            if (cached.isPresent()) {
                return cached.get();
            }
        }
        List<Float> vector = computeEmbedding(text);
        if (cache != null) {
            cache.put(key, vector);
        }
        return vector;
    }

    private List<Float> computeEmbedding(String text) {
        if (properties.bedrock().enabled()) {
            try {
                EmbeddingModel embeddingModel = embeddingModelProvider.getIfAvailable();
                if (embeddingModel == null) {
                    throw new IllegalStateException("BEDROCK_ENABLED=true but no Spring AI EmbeddingModel is configured");
                }
                float[] values = embeddingModel.embed(text);
                List<Float> vector = new ArrayList<>(values.length);
                for (float value : values) {
                    vector.add(value);
                }
                return vector;
            } catch (RuntimeException ex) {
                if (!properties.ollama().enabled()) {
                    throw ex;
                }
                log.warn("Bedrock embedding failed; falling back to Ollama model {}", properties.ollama().embeddingModel(), ex);
            }
        }
        if (properties.ollama().enabled()) {
            return ollamaEmbedding(text);
        }
        int dimensions = properties.bedrock().embeddingDimensions();
        byte[] seed = sha256(text == null ? "" : text);
        List<Float> vector = new ArrayList<>(dimensions);
        for (int i = 0; i < dimensions; i++) {
            int value = seed[i % seed.length] & 0xff;
            vector.add((value - 128) / 128.0f);
        }
        return vector;
    }

    private String cacheKey(String text) {
        String provider = properties.bedrock().enabled()
                ? "bedrock:" + properties.bedrock().embeddingModelId() + ":" + properties.bedrock().embeddingDimensions()
                : properties.ollama().enabled()
                ? "ollama:" + properties.ollama().embeddingModel() + ":" + properties.ollama().embeddingDimensions()
                : "deterministic:" + properties.bedrock().embeddingDimensions();
        return properties.redis().keyPrefix() + ":embedding:" + provider + ":" + HexFormat.of().formatHex(sha256(text == null ? "" : text));
    }

    private List<Float> ollamaEmbedding(String text) {
        OllamaEmbedResponse response = restClientBuilder
                .baseUrl(properties.ollama().baseUrl())
                .build()
                .post()
                .uri("/api/embed")
                .body(Map.of(
                        "model", properties.ollama().embeddingModel(),
                        "input", text == null ? "" : text,
                        "truncate", true,
                        "dimensions", properties.ollama().embeddingDimensions()))
                .retrieve()
                .body(OllamaEmbedResponse.class);
        if (response == null || response.embeddings() == null || response.embeddings().isEmpty()) {
            throw new IllegalStateException("Ollama returned no embeddings");
        }
        List<Float> vector = response.embeddings().getFirst();
        if (vector.size() != properties.ollama().embeddingDimensions()) {
            throw new IllegalStateException("Ollama embedding dimension mismatch: expected "
                    + properties.ollama().embeddingDimensions() + " but got " + vector.size());
        }
        return vector;
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JVM", ex);
        }
    }

    private record OllamaEmbedResponse(String model, List<List<Float>> embeddings) {
    }
}

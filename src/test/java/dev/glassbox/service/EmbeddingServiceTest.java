package dev.glassbox.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.glassbox.config.GlassboxProperties;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;

class EmbeddingServiceTest {

    private ObjectProvider<EmbeddingModel> provider;

    @BeforeEach
    void setUp() {
        provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
    }

    @Test
    void createsDeterministicVectorAtConfiguredDimension() {
        ObjectProvider<RedisEmbeddingCache> cacheProvider = mock(ObjectProvider.class);
        when(cacheProvider.getIfAvailable()).thenReturn(null);
        EmbeddingService service = new EmbeddingService(properties(8), provider, org.springframework.web.client.RestClient.builder(), cacheProvider);

        List<Float> first = service.embed("latency spike");
        List<Float> second = service.embed("latency spike");

        assertThat(first).hasSize(8);
        assertThat(first).isEqualTo(second);
    }

    private static GlassboxProperties properties(int dimensions) {
        return new GlassboxProperties(
                new GlassboxProperties.Security("dev-only-change-me-dev-only-change-me", 480),
                new GlassboxProperties.Redis(false, "glassbox", 1440, 60, 20, 60, 180),
                new GlassboxProperties.Cors(List.of("http://localhost:3000")),
                new GlassboxProperties.Memory(5, 10, 1),
                new GlassboxProperties.Bedrock("amazon.titan-embed-text-v2:0", dimensions, false, false),
                new GlassboxProperties.Ollama("http://localhost:11434", "qwen3-embedding:0.6b", dimensions, false),
                new GlassboxProperties.Taxonomy(java.util.Map.of()),
                new GlassboxProperties.Mcp("https://cockroachlabs.cloud/mcp", "", "", false)
        );
    }
}

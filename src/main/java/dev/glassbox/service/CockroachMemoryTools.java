package dev.glassbox.service;

import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.repository.SemanticMemoryRepository;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class CockroachMemoryTools {

    private final SemanticMemoryRepository semanticMemoryRepository;
    private final EmbeddingService embeddingService;
    private final GlassboxProperties properties;

    public CockroachMemoryTools(SemanticMemoryRepository semanticMemoryRepository, EmbeddingService embeddingService, GlassboxProperties properties) {
        this.semanticMemoryRepository = semanticMemoryRepository;
        this.embeddingService = embeddingService;
        this.properties = properties;
    }

    @Tool(description = "Read-only semantic memory search backed by CockroachDB vector search.")
    public String searchMemory(String query) {
        if (!properties.mcp().enabled()) {
            return "CockroachDB MCP memory introspection is disabled by configuration.";
        }
        return semanticMemoryRepository.search(embeddingService.embed(query), properties.memory().topK()).stream()
                .map(memory -> memory.id() + " [" + memory.source().value() + "] " + memory.content())
                .collect(java.util.stream.Collectors.joining("\n"));
    }
}

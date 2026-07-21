package dev.glassbox.service;

import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.domain.RankedSemanticMemory;
import dev.glassbox.repository.SemanticMemoryRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class HybridMemoryRetrievalService {

    private final MemoryQueryExpander queryExpander;
    private final EmbeddingService embeddingService;
    private final SemanticMemoryRepository semanticMemoryRepository;
    private final GlassboxProperties properties;

    public HybridMemoryRetrievalService(
            MemoryQueryExpander queryExpander,
            EmbeddingService embeddingService,
            SemanticMemoryRepository semanticMemoryRepository,
            GlassboxProperties properties
    ) {
        this.queryExpander = queryExpander;
        this.embeddingService = embeddingService;
        this.semanticMemoryRepository = semanticMemoryRepository;
        this.properties = properties;
    }

    public List<RankedSemanticMemory> retrieve(String query) {
        MemoryQueryExpander.ExpandedMemoryQuery expanded = queryExpander.expand(query);
        return semanticMemoryRepository.hybridSearch(
                expanded.original(),
                expanded.variants(),
                embeddingService.embed(expanded.original()),
                expanded.intent(),
                properties.memory().topK()
        );
    }
}

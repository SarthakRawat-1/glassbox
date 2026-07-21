package dev.glassbox.service;

import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.domain.MemorySource;
import dev.glassbox.domain.RankedSemanticMemory;
import dev.glassbox.domain.SemanticMemory;
import dev.glassbox.repository.SemanticMemoryRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class MemoryService {

    private final SemanticMemoryRepository semanticMemoryRepository;
    private final EmbeddingService embeddingService;
    private final HybridMemoryRetrievalService hybridMemoryRetrievalService;
    private final GlassboxProperties properties;

    public MemoryService(
            SemanticMemoryRepository semanticMemoryRepository,
            EmbeddingService embeddingService,
            HybridMemoryRetrievalService hybridMemoryRetrievalService,
            GlassboxProperties properties
    ) {
        this.semanticMemoryRepository = semanticMemoryRepository;
        this.embeddingService = embeddingService;
        this.hybridMemoryRetrievalService = hybridMemoryRetrievalService;
        this.properties = properties;
    }

    public SemanticMemory ingest(MemorySource source, String content, Double importanceScore) {
        return semanticMemoryRepository.insert(content, embeddingService.embed(content), source,
                importanceScore == null ? 1.0 : importanceScore);
    }

    public SemanticMemory ingest(IngestionChunk chunk) {
        return semanticMemoryRepository.insert(
                chunk.content(),
                embeddingService.embed(searchableContent(chunk)),
                chunk.source(),
                chunk.importanceScore(),
                chunk.parentDocumentId(),
                chunk.chunkIndex(),
                chunk.sourceUrl(),
                chunk.externalId(),
                chunk.title(),
                chunk.contentHash(),
                chunk.metadata()
        );
    }

    public List<SemanticMemory> search(String query) {
        List<SemanticMemory> results = hybridMemoryRetrievalService.retrieve(query).stream()
                .map(RankedSemanticMemory::memory)
                .toList();
        semanticMemoryRepository.markAccessed(results.stream().map(SemanticMemory::id).toList());
        return results;
    }

    private static String searchableContent(IngestionChunk chunk) {
        return String.join("\n",
                chunk.title() == null ? "" : chunk.title(),
                chunk.content(),
                chunk.metadata() == null ? "" : chunk.metadata());
    }
}

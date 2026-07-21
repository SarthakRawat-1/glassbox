package dev.glassbox.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class IngestionPipeline {

    private final MemoryChunker chunker;
    private final MemoryMetadataExtractor metadataExtractor;

    public IngestionPipeline(MemoryChunker chunker, MemoryMetadataExtractor metadataExtractor) {
        this.chunker = chunker;
        this.metadataExtractor = metadataExtractor;
    }

    public List<IngestionChunk> process(IngestionDocument document) {
        UUID parentDocumentId = UUID.randomUUID();
        List<String> chunks = chunker.chunk(document.content());
        java.util.ArrayList<IngestionChunk> processed = new java.util.ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            String content = chunks.get(i);
            String metadata = metadataExtractor.metadataJson(document, content, i, chunks.size());
            double importance = metadataExtractor.qualityScore(document.source(), content, document.requestedImportance());
            String hash = metadataExtractor.contentHash(document.source(), document.externalId(), i, content);
            processed.add(new IngestionChunk(document.source(), document.title(), content, document.sourceUrl(),
                    document.externalId(), parentDocumentId, i, hash, metadata, importance));
        }
        return processed;
    }
}

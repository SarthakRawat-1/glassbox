package dev.glassbox.api;

import dev.glassbox.api.dto.IngestMemoryRequest;
import dev.glassbox.api.dto.MemoryResponse;
import dev.glassbox.domain.SemanticMemory;
import dev.glassbox.service.IngestionService;
import dev.glassbox.service.MemoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/memory")
public class MemoryController {

    private final MemoryService memoryService;
    private final IngestionService ingestionService;

    public MemoryController(MemoryService memoryService, IngestionService ingestionService) {
        this.memoryService = memoryService;
        this.ingestionService = ingestionService;
    }

    @GetMapping
    public List<MemoryResponse> search(@RequestParam @NotBlank String query) {
        return memoryService.search(query).stream().map(MemoryController::toResponse).toList();
    }

    @PostMapping("/ingest")
    @ResponseStatus(HttpStatus.CREATED)
    public List<MemoryResponse> ingest(@Valid @RequestBody IngestMemoryRequest request) {
        return ingestionService.ingest(request).stream().map(MemoryController::toResponse).toList();
    }

    private static MemoryResponse toResponse(SemanticMemory memory) {
        return new MemoryResponse(memory.id(), memory.content(), memory.source().value(), memory.importanceScore(),
                memory.parentDocumentId(), memory.chunkIndex(), memory.sourceUrl(), memory.externalId(),
                memory.title(), memory.contentHash(), memory.metadata(),
                memory.createdAt(), memory.lastAccessed(), memory.distance());
    }
}

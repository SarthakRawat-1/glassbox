package dev.glassbox.service;

import dev.glassbox.api.dto.ConsolidationResponse;
import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.domain.MemorySource;
import dev.glassbox.domain.WorkingMemory;
import dev.glassbox.repository.WorkingMemoryRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ConsolidationService {

    private static final Logger log = LoggerFactory.getLogger(ConsolidationService.class);

    private final WorkingMemoryRepository workingMemoryRepository;
    private final MemoryService memoryService;
    private final GlassboxProperties properties;

    public ConsolidationService(WorkingMemoryRepository workingMemoryRepository, MemoryService memoryService, GlassboxProperties properties) {
        this.workingMemoryRepository = workingMemoryRepository;
        this.memoryService = memoryService;
        this.properties = properties;
    }

    @Scheduled(cron = "${CONSOLIDATION_CRON:0 0 3 * * *}")
    public void scheduledConsolidation() {
        ConsolidationResponse response = consolidate();
        log.info("memory_consolidation incidents={} memories={}", response.incidentsConsolidated(), response.memoriesCreated());
    }

    public ConsolidationResponse consolidate() {
        OffsetDateTime cutoff = OffsetDateTime.now().minus(properties.memory().consolidationWindow());
        Map<UUID, List<WorkingMemory>> byIncident = workingMemoryRepository.inactiveSince(cutoff).stream()
                .collect(Collectors.groupingBy(WorkingMemory::incidentId));
        AtomicInteger memoriesCreated = new AtomicInteger();
        byIncident.forEach((incidentId, memories) -> {
            memoryService.ingest(MemorySource.PAST_INCIDENT, summarize(incidentId, memories), 1.2);
            memoriesCreated.incrementAndGet();
        });
        return new ConsolidationResponse(byIncident.size(), memoriesCreated.get());
    }

    private static String summarize(UUID incidentId, List<WorkingMemory> memories) {
        String body = memories.stream()
                .map(memory -> memory.role().value() + ": " + memory.content())
                .collect(Collectors.joining("\n"));
        return "Consolidated incident " + incidentId + "\n" + body;
    }
}

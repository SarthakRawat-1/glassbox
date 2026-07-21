package dev.glassbox.seed;

import dev.glassbox.domain.MemorySource;
import dev.glassbox.service.IngestionDocument;
import dev.glassbox.service.IngestionPipeline;
import dev.glassbox.service.MemoryService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("seed")
public class MemorySeedRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(MemorySeedRunner.class);

    private final MemoryService memoryService;
    private final IngestionPipeline ingestionPipeline;

    public MemorySeedRunner(MemoryService memoryService, IngestionPipeline ingestionPipeline) {
        this.memoryService = memoryService;
        this.ingestionPipeline = ingestionPipeline;
    }

    @Override
    public void run(String... args) {
        List<SeedMemory> memories = SeedDataset.memories();
        memories.forEach(memory -> ingestionPipeline.process(new IngestionDocument(
                        memory.source(),
                        memory.title(),
                        memory.content(),
                        null,
                        "seed:" + memory.title(),
                        memory.importanceScore()))
                .forEach(memoryService::ingest));
        log.info("seeded_semantic_memory count={}", memories.size());
    }

    record SeedMemory(MemorySource source, String title, String content, double importanceScore) {
    }

    static final class SeedDataset {
        private static final List<String> SERVICES = List.of(
                "checkout", "payments", "orders", "inventory", "search", "notifications",
                "identity", "billing", "recommendations", "shipping", "catalog", "support"
        );

        private static List<SeedMemory> memories() {
            java.util.ArrayList<SeedMemory> memories = new java.util.ArrayList<>();
            for (String service : SERVICES) {
                memories.add(new SeedMemory(MemorySource.RUNBOOK, service + " runbook",
                        "Runbook for " + service + ": verify deploy timeline, saturation metrics, dependency error rates, queue depth, and rollback readiness before taking mitigation.",
                        1.0));
                memories.add(new SeedMemory(MemorySource.POSTMORTEM, service + " postmortem",
                        "Postmortem for " + service + ": a partial outage was caused by retries amplifying upstream latency. Resolution was to cap retries, increase circuit breaker sensitivity, and add dashboard alerts.",
                        1.2));
                memories.add(new SeedMemory(MemorySource.GITHUB_ISSUE, service + " GitHub issue",
                        "GitHub issue for " + service + ": closed incident bug where elevated 5xx responses followed a configuration change. Top resolution comment: fixed by reverting the config and adding validation.",
                        0.9));
                memories.add(new SeedMemory(MemorySource.PAST_INCIDENT, service + " past incident",
                        "Past incident for " + service + ": customer impact lasted 24 minutes. Root cause was missed capacity headroom during a regional traffic shift. Mitigation was traffic shedding plus hot partition analysis.",
                        1.1));
                memories.add(new SeedMemory(MemorySource.RUNBOOK, service + " escalation checklist",
                        "Escalation checklist for " + service + ": assign incident commander, freeze risky deploys, capture exact customer impact, preserve logs, and record every mitigation decision.",
                        0.8));
            }
            return memories;
        }
    }
}

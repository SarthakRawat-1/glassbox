package dev.glassbox.repository;

import static org.assertj.core.api.Assertions.assertThat;

import dev.glassbox.domain.MemoryRole;
import dev.glassbox.domain.MemorySource;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.CockroachContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class CockroachMemoryIntegrationTest {

    private static final DockerImageName COCKROACH_IMAGE = DockerImageName.parse("cockroachdb/cockroach:v25.4.12");

    @Container
    static final CockroachContainer COCKROACH = new CockroachContainer(COCKROACH_IMAGE);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", COCKROACH::getJdbcUrl);
        registry.add("spring.datasource.username", COCKROACH::getUsername);
        registry.add("spring.datasource.password", COCKROACH::getPassword);
        registry.add("spring.ai.model.chat", () -> "none");
        registry.add("spring.ai.model.embedding", () -> "none");
        registry.add("glassbox.mcp.enabled", () -> "false");
        registry.add("glassbox.bedrock.enabled", () -> "false");
    }

    @Autowired
    JdbcClient jdbcClient;

    @Autowired
    IncidentRepository incidentRepository;

    @Autowired
    SemanticMemoryRepository semanticMemoryRepository;

    @Autowired
    WorkingMemoryRepository workingMemoryRepository;

    @Autowired
    DecisionLogRepository decisionLogRepository;

    @Test
    void migrationCreatesCockroachMemorySchema() {
        List<String> tables = jdbcClient.sql("""
                        SELECT table_name
                        FROM information_schema.tables
                        WHERE table_schema = 'public'
                        """)
                .query(String.class)
                .list();

        assertThat(tables).contains("working_memory", "semantic_memory", "decision_log", "incidents");
    }

    @Test
    void semanticMemoryVectorSearchReturnsNearestRows() {
        semanticMemoryRepository.insert("checkout latency runbook", vector(0.1f), MemorySource.RUNBOOK, 1.0);
        semanticMemoryRepository.insert("billing error runbook", vector(0.9f), MemorySource.RUNBOOK, 1.0);

        var results = semanticMemoryRepository.search(vector(0.1f), 1);

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().content()).contains("checkout latency");
    }

    @Test
    void replayQueriesMemoryAsOfDecisionTime() {
        var incident = incidentRepository.create("Replay integration incident");
        UUID sessionId = UUID.randomUUID();
        var semantic = semanticMemoryRepository.insert("payments incident memory", vector(0.2f), MemorySource.POSTMORTEM, 1.0);
        var working = workingMemoryRepository.insert(sessionId, incident.id(), MemoryRole.USER, "timeouts after deploy");
        var decision = decisionLogRepository.insert(incident.id(), "rollback payments", "memory supported rollback",
                List.of(semantic.id(), working.id()), null);

        var semanticAsOf = semanticMemoryRepository.findByIdsAsOf(decision.memoryIdsUsed(), decision.decidedAt());
        var workingAsOf = workingMemoryRepository.findByIdsAsOf(decision.memoryIdsUsed(), decision.decidedAt());

        assertThat(semanticAsOf).extracting("content").contains("payments incident memory");
        assertThat(workingAsOf).extracting("content").contains("timeouts after deploy");
    }

    private static List<Float> vector(float value) {
        return java.util.Collections.nCopies(1024, value);
    }
}

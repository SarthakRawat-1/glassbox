package dev.glassbox.repository;

import dev.glassbox.domain.DecisionLog;
import dev.glassbox.service.DecisionIntegrityService.DecisionIntegrity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DecisionLogRepository {

    private final JdbcClient jdbcClient;

    public DecisionLogRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public DecisionLog insert(UUID incidentId, String actionTaken, String reasoning, List<UUID> memoryIdsUsed, UUID relatedDecisionId) {
        return insert(incidentId, actionTaken, reasoning, "{}", memoryIdsUsed, "[]", "system", "system", null,
                new DecisionIntegrity("GENESIS", null, "SHA-256", "{}"), relatedDecisionId);
    }

    public DecisionLog insert(UUID incidentId, String actionTaken, String reasoning, List<UUID> memoryIdsUsed, String retrievalTrace, UUID relatedDecisionId) {
        return insert(incidentId, actionTaken, reasoning, "{}", memoryIdsUsed, retrievalTrace, "system", "system", null,
                new DecisionIntegrity("GENESIS", null, "SHA-256", "{}"), relatedDecisionId);
    }

    public DecisionLog insert(
            UUID incidentId,
            String actionTaken,
            String reasoning,
            String decisionPayload,
            List<UUID> memoryIdsUsed,
            String retrievalTrace,
            String actorId,
            String actorType,
            String requestId,
            DecisionIntegrity integrity,
            UUID relatedDecisionId
    ) {
        return jdbcClient.sql("""
                        INSERT INTO decision_log (
                          incident_id, action_taken, reasoning, decision_payload, memory_ids_used, retrieval_trace,
                          actor_id, actor_type, request_id, previous_hash, decision_hash, hash_algorithm,
                          integrity_payload, related_decision_id
                        )
                        VALUES (
                          :incidentId, :actionTaken, :reasoning, :decisionPayload::JSONB, :memoryIdsUsed, :retrievalTrace::JSONB,
                          :actorId, :actorType, :requestId, :previousHash, :decisionHash, :hashAlgorithm,
                          :integrityPayload::JSONB, :relatedDecisionId
                        )
                        RETURNING *
                        """)
                .param("incidentId", incidentId)
                .param("actionTaken", actionTaken)
                .param("reasoning", reasoning)
                .param("decisionPayload", decisionPayload == null || decisionPayload.isBlank() ? "{}" : decisionPayload)
                .param("memoryIdsUsed", memoryIdsUsed.toArray(UUID[]::new))
                .param("retrievalTrace", retrievalTrace == null || retrievalTrace.isBlank() ? "[]" : retrievalTrace)
                .param("actorId", actorId)
                .param("actorType", actorType)
                .param("requestId", requestId)
                .param("previousHash", integrity.previousHash())
                .param("decisionHash", integrity.decisionHash())
                .param("hashAlgorithm", integrity.hashAlgorithm())
                .param("integrityPayload", integrity.integrityPayload())
                .param("relatedDecisionId", relatedDecisionId)
                .query(SqlMappings.DECISION_LOG)
                .single();
    }

    public Optional<DecisionLog> findById(UUID id) {
        return jdbcClient.sql("SELECT * FROM decision_log WHERE id = :id")
                .param("id", id)
                .query(SqlMappings.DECISION_LOG)
                .optional();
    }

    public List<DecisionLog> findByIncident(UUID incidentId) {
        return jdbcClient.sql("""
                        SELECT * FROM decision_log
                        WHERE incident_id = :incidentId
                        ORDER BY decided_at, id
                        """)
                .param("incidentId", incidentId)
                .query(SqlMappings.DECISION_LOG)
                .list();
    }

    public Optional<String> findLatestHashByIncident(UUID incidentId) {
        return jdbcClient.sql("""
                        SELECT decision_hash FROM decision_log
                        WHERE incident_id = :incidentId AND decision_hash IS NOT NULL
                        ORDER BY decided_at DESC, id DESC
                        LIMIT 1
                        """)
                .param("incidentId", incidentId)
                .query(String.class)
                .optional();
    }
}

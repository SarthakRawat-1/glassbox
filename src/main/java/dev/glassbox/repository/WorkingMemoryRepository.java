package dev.glassbox.repository;

import dev.glassbox.domain.MemoryRole;
import dev.glassbox.domain.WorkingMemory;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class WorkingMemoryRepository {

    private final JdbcClient jdbcClient;

    public WorkingMemoryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public WorkingMemory insert(UUID sessionId, UUID incidentId, MemoryRole role, String content) {
        return jdbcClient.sql("""
                        INSERT INTO working_memory (session_id, incident_id, role, content)
                        VALUES (:sessionId, :incidentId, :role, :content)
                        RETURNING *
                        """)
                .param("sessionId", sessionId)
                .param("incidentId", incidentId)
                .param("role", role.value())
                .param("content", content)
                .query(SqlMappings.WORKING_MEMORY)
                .single();
    }

    public List<WorkingMemory> recentForSession(UUID sessionId, int limit) {
        return jdbcClient.sql("""
                        SELECT * FROM working_memory
                        WHERE session_id = :sessionId
                        ORDER BY created_at DESC
                        LIMIT :limit
                        """)
                .param("sessionId", sessionId)
                .param("limit", limit)
                .query(SqlMappings.WORKING_MEMORY)
                .list();
    }

    public List<WorkingMemory> findByIncident(UUID incidentId) {
        return jdbcClient.sql("""
                        SELECT * FROM working_memory
                        WHERE incident_id = :incidentId
                        ORDER BY created_at,
                                 CASE role
                                   WHEN 'user' THEN 0
                                   WHEN 'agent' THEN 1
                                   ELSE 2
                                 END,
                                 id
                        """)
                .param("incidentId", incidentId)
                .query(SqlMappings.WORKING_MEMORY)
                .list();
    }

    public List<WorkingMemory> inactiveSince(OffsetDateTime cutoff) {
        return jdbcClient.sql("""
                        SELECT * FROM working_memory
                        WHERE incident_id IN (
                          SELECT incident_id
                          FROM working_memory
                          GROUP BY incident_id
                          HAVING max(created_at) < :cutoff
                        )
                        ORDER BY incident_id, created_at
                        """)
                .param("cutoff", cutoff)
                .query(SqlMappings.WORKING_MEMORY)
                .list();
    }

    public List<WorkingMemory> findByIdsAsOf(List<UUID> ids, OffsetDateTime asOf) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql("""
                        SELECT * FROM working_memory AS OF SYSTEM TIME '%s'
                        WHERE id = ANY(:ids)
                        """.formatted(asOfLiteral(asOf)))
                .param("ids", ids.toArray(UUID[]::new))
                .query(SqlMappings.WORKING_MEMORY)
                .list();
    }

    public List<WorkingMemory> findByIds(List<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql("SELECT * FROM working_memory WHERE id = ANY(:ids)")
                .param("ids", ids.toArray(UUID[]::new))
                .query(SqlMappings.WORKING_MEMORY)
                .list();
    }

    private static String asOfLiteral(OffsetDateTime asOf) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(asOf).replace("'", "''");
    }
}

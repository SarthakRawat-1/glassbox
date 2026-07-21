package dev.glassbox.repository;

import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.Incident;
import dev.glassbox.domain.IncidentStatus;
import dev.glassbox.domain.MemoryRole;
import dev.glassbox.domain.MemorySource;
import dev.glassbox.domain.SemanticMemory;
import dev.glassbox.domain.WorkingMemory;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;

final class SqlMappings {

    static final RowMapper<Incident> INCIDENT = (rs, rowNum) -> new Incident(
            uuid(rs, "id"),
            rs.getString("title"),
            IncidentStatus.valueOf(rs.getString("status").toUpperCase()),
            offsetDateTime(rs, "created_at"),
            offsetDateTime(rs, "updated_at")
    );

    static final RowMapper<WorkingMemory> WORKING_MEMORY = (rs, rowNum) -> new WorkingMemory(
            uuid(rs, "id"),
            uuid(rs, "session_id"),
            uuid(rs, "incident_id"),
            MemoryRole.valueOf(rs.getString("role").toUpperCase()),
            rs.getString("content"),
            offsetDateTime(rs, "created_at")
    );

    static final RowMapper<SemanticMemory> SEMANTIC_MEMORY = (rs, rowNum) -> new SemanticMemory(
            uuid(rs, "id"),
            rs.getString("content"),
            MemorySource.valueOf(rs.getString("source").toUpperCase()),
            rs.getDouble("importance_score"),
            uuidOrNull(rs, "parent_document_id"),
            hasColumn(rs, "chunk_index") ? rs.getInt("chunk_index") : 0,
            stringOrNull(rs, "source_url"),
            stringOrNull(rs, "external_id"),
            stringOrNull(rs, "title"),
            stringOrNull(rs, "content_hash"),
            hasColumn(rs, "metadata") ? rs.getString("metadata") : "{}",
            offsetDateTime(rs, "created_at"),
            offsetDateTime(rs, "last_accessed"),
            hasColumn(rs, "distance") ? rs.getDouble("distance") : 0.0
    );

    static final RowMapper<DecisionLog> DECISION_LOG = (rs, rowNum) -> new DecisionLog(
            uuid(rs, "id"),
            uuid(rs, "incident_id"),
            offsetDateTime(rs, "decided_at"),
            rs.getString("action_taken"),
            rs.getString("reasoning"),
            stringOrDefault(rs, "decision_payload", "{}"),
            uuidArray(rs.getArray("memory_ids_used")),
            rs.getString("retrieval_trace"),
            stringOrDefault(rs, "actor_id", "system"),
            stringOrDefault(rs, "actor_type", "system"),
            stringOrNull(rs, "request_id"),
            stringOrNull(rs, "previous_hash"),
            stringOrNull(rs, "decision_hash"),
            stringOrDefault(rs, "hash_algorithm", "SHA-256"),
            stringOrDefault(rs, "integrity_payload", "{}"),
            uuidOrNull(rs, "related_decision_id")
    );

    private SqlMappings() {
    }

    private static UUID uuid(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, UUID.class);
    }

    private static UUID uuidOrNull(ResultSet rs, String column) throws SQLException {
        if (!hasColumn(rs, column)) {
            return null;
        }
        return rs.getObject(column, UUID.class);
    }

    private static String stringOrNull(ResultSet rs, String column) throws SQLException {
        if (!hasColumn(rs, column)) {
            return null;
        }
        return rs.getString(column);
    }

    private static String stringOrDefault(ResultSet rs, String column, String fallback) throws SQLException {
        String value = stringOrNull(rs, column);
        return value == null ? fallback : value;
    }

    private static OffsetDateTime offsetDateTime(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, OffsetDateTime.class);
    }

    private static List<UUID> uuidArray(Array array) throws SQLException {
        if (array == null) {
            return List.of();
        }
        Object[] values = (Object[]) array.getArray();
        return Arrays.stream(values).map(value -> UUID.fromString(value.toString())).toList();
    }

    private static boolean hasColumn(ResultSet rs, String column) {
        try {
            rs.findColumn(column);
            return true;
        } catch (SQLException ex) {
            return false;
        }
    }
}

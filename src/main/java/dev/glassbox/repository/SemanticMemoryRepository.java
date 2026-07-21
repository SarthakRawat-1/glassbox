package dev.glassbox.repository;

import dev.glassbox.domain.MemorySource;
import dev.glassbox.domain.MemorySearchIntent;
import dev.glassbox.domain.MemorySearchTrace;
import dev.glassbox.domain.RankedSemanticMemory;
import dev.glassbox.domain.SemanticMemory;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class SemanticMemoryRepository {

    private final JdbcClient jdbcClient;

    public SemanticMemoryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public SemanticMemory insert(String content, List<Float> embedding, MemorySource source, double importanceScore) {
        return insert(content, embedding, source, importanceScore, null, 0, null, null, null, null, "{}");
    }

    public SemanticMemory insert(
            String content,
            List<Float> embedding,
            MemorySource source,
            double importanceScore,
            UUID parentDocumentId,
            int chunkIndex,
            String sourceUrl,
            String externalId,
            String title,
            String contentHash,
            String metadata
    ) {
        if (contentHash != null && findByContentHash(contentHash).isPresent()) {
            return findByContentHash(contentHash).orElseThrow();
        }
        return jdbcClient.sql("""
                        INSERT INTO semantic_memory (
                          content, embedding, source, importance_score,
                          parent_document_id, chunk_index, source_url, external_id,
                          title, content_hash, metadata
                        )
                        VALUES (
                          :content, :embedding::VECTOR, :source, :importanceScore,
                          :parentDocumentId, :chunkIndex, :sourceUrl, :externalId,
                          :title, :contentHash, :metadata::JSONB
                        )
                        RETURNING id, content, source, importance_score,
                                  parent_document_id, chunk_index, source_url, external_id,
                                  title, content_hash, metadata,
                                  created_at, last_accessed, 0.0 AS distance
                        """)
                .param("content", content)
                .param("embedding", vectorLiteral(embedding))
                .param("source", source.value())
                .param("importanceScore", importanceScore)
                .param("parentDocumentId", parentDocumentId)
                .param("chunkIndex", chunkIndex)
                .param("sourceUrl", sourceUrl)
                .param("externalId", externalId)
                .param("title", title)
                .param("contentHash", contentHash)
                .param("metadata", metadata == null || metadata.isBlank() ? "{}" : metadata)
                .query(SqlMappings.SEMANTIC_MEMORY)
                .single();
    }

    public Optional<SemanticMemory> findByContentHash(String contentHash) {
        if (contentHash == null || contentHash.isBlank()) {
            return Optional.empty();
        }
        return jdbcClient.sql("""
                        SELECT id, content, source, importance_score,
                               parent_document_id, chunk_index, source_url, external_id,
                               title, content_hash, metadata,
                               created_at, last_accessed, 0.0 AS distance
                        FROM semantic_memory
                        WHERE content_hash = :contentHash
                        """)
                .param("contentHash", contentHash)
                .query(SqlMappings.SEMANTIC_MEMORY)
                .optional();
    }

    public List<SemanticMemory> search(List<Float> embedding, int limit) {
        return jdbcClient.sql("""
                        SELECT id, content, source, importance_score,
                               parent_document_id, chunk_index, source_url, external_id,
                               title, content_hash, metadata,
                               created_at, last_accessed,
                               embedding <=> :embedding::VECTOR AS distance
                        FROM semantic_memory
                        ORDER BY embedding <=> :embedding::VECTOR
                        LIMIT :limit
                        """)
                .param("embedding", vectorLiteral(embedding))
                .param("limit", limit)
                .query(SqlMappings.SEMANTIC_MEMORY)
                .list();
    }

    public List<RankedSemanticMemory> hybridSearch(
            String originalQuery,
            List<String> queryVariants,
            List<Float> embedding,
            MemorySearchIntent intent,
            int limit
    ) {
        String joinedQuery = String.join(" ", queryVariants.isEmpty() ? List.of(originalQuery) : queryVariants);
        int candidateLimit = Math.max(limit * 6, 30);
        return jdbcClient.sql("""
                        WITH candidates AS (
                          SELECT id, content, source, importance_score,
                                 parent_document_id, chunk_index, source_url, external_id,
                                 title, content_hash, metadata,
                                 created_at, last_accessed,
                                 (embedding <=> :embedding::VECTOR)::FLOAT8 AS vector_distance,
                                 ts_rank(search_vector, plainto_tsquery('english', :query))::FLOAT8 AS text_score,
                                 similarity(content, :query)::FLOAT8 AS trigram_score
                          FROM semantic_memory
                          WHERE search_vector @@ plainto_tsquery('english', :query)
                             OR content % :query
                             OR id IN (
                               SELECT id
                               FROM semantic_memory
                               ORDER BY embedding <=> :embedding::VECTOR
                               LIMIT :candidateLimit
                             )
                        ),
                        scored AS (
                          SELECT *,
                                 greatest(0.0::FLOAT8, 1.0::FLOAT8 - vector_distance) AS vector_score,
                                 CASE
                                   WHEN :intent = 'ACTION' AND source = 'runbook' THEN 0.18::FLOAT8
                                   WHEN :intent = 'PRIOR_INCIDENT' AND source IN ('past_incident','postmortem') THEN 0.18::FLOAT8
                                   WHEN :intent = 'KNOWN_BUG' AND source = 'github_issue' THEN 0.18::FLOAT8
                                   WHEN :intent = 'GENERAL' THEN 0.05::FLOAT8
                                   ELSE 0.0::FLOAT8
                                 END AS source_boost,
                                 CASE
                                   WHEN created_at > now() - INTERVAL '30 days' THEN 0.08::FLOAT8
                                   WHEN created_at > now() - INTERVAL '180 days' THEN 0.04::FLOAT8
                                   ELSE 0.0::FLOAT8
                                 END AS recency_boost,
                                 least(0.12::FLOAT8, greatest(0.0::FLOAT8, (importance_score::FLOAT8 - 1.0::FLOAT8) * 0.08::FLOAT8)) AS importance_boost
                          FROM candidates
                        )
                        SELECT id, content, source, importance_score,
                               parent_document_id, chunk_index, source_url, external_id,
                               title, content_hash, metadata,
                               created_at, last_accessed,
                               vector_distance AS distance,
                               vector_score,
                               text_score,
                               trigram_score,
                               source_boost,
                               recency_boost,
                               importance_boost,
                               (
                                 vector_score * 0.52::FLOAT8
                                 + least(1.0::FLOAT8, text_score * 4.0::FLOAT8) * 0.26::FLOAT8
                                 + trigram_score * 0.14::FLOAT8
                                 + source_boost
                                 + recency_boost
                                 + importance_boost
                               ) AS final_score
                        FROM scored
                        ORDER BY final_score DESC, vector_distance ASC
                        LIMIT :limit
                        """)
                .param("embedding", vectorLiteral(embedding))
                .param("query", joinedQuery)
                .param("intent", intent.name())
                .param("candidateLimit", candidateLimit)
                .param("limit", limit)
                .query(RANKED_SEMANTIC_MEMORY)
                .list();
    }

    private static final RowMapper<RankedSemanticMemory> RANKED_SEMANTIC_MEMORY = (rs, rowNum) -> {
        SemanticMemory memory = SqlMappings.SEMANTIC_MEMORY.mapRow(rs, rowNum);
        MemorySearchTrace trace = new MemorySearchTrace(
                memory.id(),
                doubleValue(rs, "vector_score"),
                doubleValue(rs, "text_score"),
                doubleValue(rs, "trigram_score"),
                doubleValue(rs, "source_boost"),
                doubleValue(rs, "recency_boost"),
                doubleValue(rs, "importance_boost"),
                doubleValue(rs, "final_score")
        );
        return new RankedSemanticMemory(memory, trace);
    };

    private static double doubleValue(ResultSet rs, String column) throws SQLException {
        return rs.getDouble(column);
    }

    public void markAccessed(List<UUID> ids) {
        if (!ids.isEmpty()) {
            jdbcClient.sql("UPDATE semantic_memory SET last_accessed = now() WHERE id = ANY(:ids)")
                    .param("ids", ids.toArray(UUID[]::new))
                    .update();
        }
    }

    public List<SemanticMemory> findByIdsAsOf(List<UUID> ids, OffsetDateTime asOf) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql("""
                        SELECT id, content, source, importance_score,
                               parent_document_id, chunk_index, source_url, external_id,
                               title, content_hash, metadata,
                               created_at, last_accessed, 0.0 AS distance
                        FROM semantic_memory AS OF SYSTEM TIME '%s'
                        WHERE id = ANY(:ids)
                        """.formatted(asOfLiteral(asOf)))
                .param("ids", ids.toArray(UUID[]::new))
                .query(SqlMappings.SEMANTIC_MEMORY)
                .list();
    }

    public List<SemanticMemory> findByIds(List<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql("""
                        SELECT id, content, source, importance_score,
                               parent_document_id, chunk_index, source_url, external_id,
                               title, content_hash, metadata,
                               created_at, last_accessed, 0.0 AS distance
                        FROM semantic_memory
                        WHERE id = ANY(:ids)
                        """)
                .param("ids", ids.toArray(UUID[]::new))
                .query(SqlMappings.SEMANTIC_MEMORY)
                .list();
    }

    static String vectorLiteral(List<Float> values) {
        return values.stream()
                .map(value -> Float.toString(value))
                .collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    private static String asOfLiteral(OffsetDateTime asOf) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(asOf).replace("'", "''");
    }
}

package dev.glassbox.repository;

import dev.glassbox.domain.Incident;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class IncidentRepository {

    private final JdbcClient jdbcClient;

    public IncidentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Incident create(String title) {
        return jdbcClient.sql("""
                        INSERT INTO incidents (title)
                        VALUES (:title)
                        RETURNING *
                        """)
                .param("title", title)
                .query(SqlMappings.INCIDENT)
                .single();
    }

    public Optional<Incident> findById(UUID id) {
        return jdbcClient.sql("SELECT * FROM incidents WHERE id = :id")
                .param("id", id)
                .query(SqlMappings.INCIDENT)
                .optional();
    }
}

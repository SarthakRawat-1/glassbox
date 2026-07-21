package dev.glassbox.repository;

import dev.glassbox.domain.AppRole;
import dev.glassbox.domain.AppUser;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AppUserRepository {

    private static final RowMapper<AppUser> APP_USER = (rs, rowNum) -> new AppUser(
            rs.getObject("id", UUID.class),
            rs.getString("email"),
            rs.getString("display_name"),
            rs.getString("password_hash"),
            AppRole.valueOf(rs.getString("role")),
            rs.getObject("created_at", OffsetDateTime.class),
            rs.getObject("last_login_at", OffsetDateTime.class)
    );

    private final JdbcClient jdbcClient;

    public AppUserRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public AppUser create(String email, String displayName, String passwordHash, AppRole role) {
        try {
            return jdbcClient.sql("""
                            INSERT INTO app_users (email, display_name, password_hash, role)
                            VALUES (:email, :displayName, :passwordHash, :role)
                            RETURNING *
                            """)
                    .param("email", normalizeEmail(email))
                    .param("displayName", displayName)
                    .param("passwordHash", passwordHash)
                    .param("role", role.name())
                    .query(APP_USER)
                    .single();
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("An account already exists for this email");
        }
    }

    public Optional<AppUser> findByEmail(String email) {
        return jdbcClient.sql("SELECT * FROM app_users WHERE email = :email")
                .param("email", normalizeEmail(email))
                .query(APP_USER)
                .optional();
    }

    public AppUser updateCredentialsAndRole(String email, String displayName, String passwordHash, AppRole role) {
        return jdbcClient.sql("""
                        UPDATE app_users
                        SET display_name = :displayName,
                            password_hash = :passwordHash,
                            role = :role
                        WHERE email = :email
                        RETURNING *
                        """)
                .param("email", normalizeEmail(email))
                .param("displayName", displayName)
                .param("passwordHash", passwordHash)
                .param("role", role.name())
                .query(APP_USER)
                .single();
    }

    public Optional<AppUser> findById(UUID id) {
        return jdbcClient.sql("SELECT * FROM app_users WHERE id = :id")
                .param("id", id)
                .query(APP_USER)
                .optional();
    }

    public void markLogin(UUID id) {
        jdbcClient.sql("UPDATE app_users SET last_login_at = now() WHERE id = :id")
                .param("id", id)
                .update();
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}

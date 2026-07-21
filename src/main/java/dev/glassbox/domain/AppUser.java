package dev.glassbox.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AppUser(
        UUID id,
        String email,
        String displayName,
        String passwordHash,
        AppRole role,
        OffsetDateTime createdAt,
        OffsetDateTime lastLoginAt
) {
}

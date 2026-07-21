package dev.glassbox.domain;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String email, String displayName, AppRole role, String tokenId, long expiresAtEpochSeconds) {
}

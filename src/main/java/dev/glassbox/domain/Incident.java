package dev.glassbox.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Incident(UUID id, String title, IncidentStatus status, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
}

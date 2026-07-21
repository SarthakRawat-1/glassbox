package dev.glassbox.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record IncidentResponse(UUID incidentId, String title, String status, OffsetDateTime createdAt) {
}

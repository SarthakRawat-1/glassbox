package dev.glassbox.api.dto;

import java.util.UUID;

public record MemoryScoreTraceResponse(
        UUID memoryId,
        double vectorScore,
        double textScore,
        double trigramScore,
        double sourceBoost,
        double recencyBoost,
        double importanceBoost,
        double finalScore
) {
}

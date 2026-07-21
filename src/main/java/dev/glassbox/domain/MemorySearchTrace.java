package dev.glassbox.domain;

import java.util.UUID;

public record MemorySearchTrace(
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

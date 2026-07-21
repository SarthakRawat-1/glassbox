package dev.glassbox.service;

import dev.glassbox.api.dto.MemoryScoreTraceResponse;
import dev.glassbox.domain.MemorySearchTrace;
import java.util.List;

public final class MemoryTraceMapper {

    private MemoryTraceMapper() {
    }

    public static MemoryScoreTraceResponse toResponse(MemorySearchTrace trace) {
        return new MemoryScoreTraceResponse(
                trace.memoryId(),
                trace.vectorScore(),
                trace.textScore(),
                trace.trigramScore(),
                trace.sourceBoost(),
                trace.recencyBoost(),
                trace.importanceBoost(),
                trace.finalScore()
        );
    }

    public static List<MemoryScoreTraceResponse> emptyResponseTrace() {
        return List.of();
    }
}

package dev.glassbox.api.dto;

public record DecisionIntegrityResponse(
        String hashAlgorithm,
        String previousHash,
        String decisionHash,
        String integrityPayload,
        boolean valid
) {
}

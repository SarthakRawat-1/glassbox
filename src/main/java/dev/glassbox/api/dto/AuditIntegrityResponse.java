package dev.glassbox.api.dto;

import java.util.List;
import java.util.UUID;

public record AuditIntegrityResponse(
        String hashAlgorithm,
        boolean valid,
        int decisionCount,
        String chainHead,
        List<Decision> decisions
) {
    public record Decision(
            UUID decisionId,
            int chainPosition,
            String previousHash,
            String decisionHash,
            String expectedHash,
            boolean linkageValid,
            boolean hashValid,
            boolean valid
    ) {
    }
}

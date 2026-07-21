package dev.glassbox.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import dev.glassbox.domain.AuditActor;
import dev.glassbox.domain.DecisionLog;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DecisionIntegrityService {

    public static final String HASH_ALGORITHM = "SHA-256";
    private static final String GENESIS_HASH = "GENESIS";

    private final ObjectMapper objectMapper;

    public DecisionIntegrityService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper.copy()
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    }

    public DecisionIntegrity create(
            UUID incidentId,
            String actionTaken,
            String reasoning,
            String decisionPayload,
            List<UUID> memoryIdsUsed,
            String retrievalTrace,
            UUID relatedDecisionId,
            AuditActor actor,
            String previousHash
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("incident_id", incidentId.toString());
        payload.put("action_taken", actionTaken);
        payload.put("reasoning", reasoning);
        payload.put("decision_payload", normalizedJson(decisionPayload, Map.of()));
        payload.put("memory_ids_used", memoryIdsUsed.stream().map(UUID::toString).sorted().toList());
        payload.put("retrieval_trace", normalizedJson(retrievalTrace, List.of()));
        payload.put("related_decision_id", relatedDecisionId == null ? null : relatedDecisionId.toString());
        payload.put("actor_id", actor.id());
        payload.put("actor_type", actor.type());
        payload.put("request_id", actor.requestId());

        String payloadJson = toJson(payload);
        String linkedPreviousHash = previousHash == null || previousHash.isBlank() ? GENESIS_HASH : previousHash;
        String decisionHash = sha256(linkedPreviousHash + "\n" + payloadJson);
        return new DecisionIntegrity(linkedPreviousHash, decisionHash, HASH_ALGORITHM, payloadJson);
    }

    public IntegrityVerification verify(List<DecisionLog> decisions) {
        List<IntegrityDecision> rows = new ArrayList<>();
        String expectedPreviousHash = GENESIS_HASH;
        boolean valid = true;
        for (int index = 0; index < decisions.size(); index++) {
            DecisionLog decision = decisions.get(index);
            String storedPrevious = fallback(decision.previousHash(), GENESIS_HASH);
            String expectedHash = decision.integrityPayload() == null || decision.integrityPayload().isBlank()
                    ? null
                    : sha256(storedPrevious + "\n" + canonicalJson(decision.integrityPayload()));
            boolean linkageValid = expectedPreviousHash.equals(storedPrevious);
            boolean hashValid = expectedHash != null && expectedHash.equals(decision.decisionHash());
            boolean rowValid = linkageValid && hashValid && HASH_ALGORITHM.equalsIgnoreCase(decision.hashAlgorithm());
            rows.add(new IntegrityDecision(
                    decision.id(),
                    index + 1,
                    storedPrevious,
                    decision.decisionHash(),
                    expectedHash,
                    linkageValid,
                    hashValid,
                    rowValid
            ));
            valid = valid && rowValid;
            expectedPreviousHash = decision.decisionHash() == null || decision.decisionHash().isBlank()
                    ? expectedPreviousHash
                    : decision.decisionHash();
        }
        return new IntegrityVerification(
                HASH_ALGORITHM,
                valid,
                decisions.size(),
                decisions.isEmpty() ? GENESIS_HASH : fallback(decisions.getLast().decisionHash(), GENESIS_HASH),
                rows
        );
    }

    public boolean verifyDecisionHash(DecisionLog decision) {
        if (decision.integrityPayload() == null || decision.integrityPayload().isBlank()
                || decision.decisionHash() == null || decision.decisionHash().isBlank()) {
            return false;
        }
        String storedPrevious = fallback(decision.previousHash(), GENESIS_HASH);
        String expectedHash = sha256(storedPrevious + "\n" + canonicalJson(decision.integrityPayload()));
        return HASH_ALGORITHM.equalsIgnoreCase(decision.hashAlgorithm()) && expectedHash.equals(decision.decisionHash());
    }

    private Object normalizedJson(String json, Object fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (JsonProcessingException ex) {
            return json;
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize decision integrity payload", ex);
        }
    }

    private String canonicalJson(String json) {
        return toJson(normalizedJson(json, Map.of()));
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Missing SHA-256 implementation", ex);
        }
    }

    private static String fallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public record DecisionIntegrity(String previousHash, String decisionHash, String hashAlgorithm, String integrityPayload) {
    }

    public record IntegrityVerification(
            String hashAlgorithm,
            boolean valid,
            int decisionCount,
            String chainHead,
            List<IntegrityDecision> decisions
    ) {
    }

    public record IntegrityDecision(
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

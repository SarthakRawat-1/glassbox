package dev.glassbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.domain.MemorySource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class MemoryMetadataExtractor {

    private static final Pattern SEVERITY_PATTERN = Pattern.compile("\\b(SEV[ -]?[0-4]|P[0-4])\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HTTP_PATTERN = Pattern.compile("\\b(?:HTTP\\s*)?([45]\\d{2})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXCEPTION_PATTERN = Pattern.compile("\\b([A-Z][A-Za-z0-9]+(?:Exception|Error))\\b");
    private static final Pattern KUBERNETES_PATTERN = Pattern.compile("\\b(CrashLoopBackOff|OOMKilled|ImagePullBackOff|ErrImagePull|BackOff|FailedScheduling)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern REGION_PATTERN = Pattern.compile("\\b(us|eu|ap|sa|ca|me|af)-(central|north|south|east|west|northeast|southeast|southwest|northwest)-\\d\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern COMMIT_PATTERN = Pattern.compile("\\b[0-9a-f]{7,40}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEPLOY_PATTERN = Pattern.compile("\\b(v?\\d+\\.\\d+\\.\\d+(?:[-+][A-Za-z0-9_.-]+)?|build[-_][A-Za-z0-9_.-]+|release[-_][A-Za-z0-9_.-]+)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ARN_PATTERN = Pattern.compile("\\barn:aws:[A-Za-z0-9:/_.-]+\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern URL_PATTERN = Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);
    private static final Pattern MENTION_PATTERN = Pattern.compile("<@([A-Z0-9]+)>|@([A-Za-z0-9_.-]+)");

    private final ObjectMapper objectMapper;
    private final GlassboxProperties properties;

    public MemoryMetadataExtractor(ObjectMapper objectMapper, GlassboxProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public String metadataJson(IngestionDocument document, String chunkContent, int chunkIndex, int chunkCount) {
        try {
            Map<String, Object> metadata = new LinkedHashMap<>();
            String combined = safe(document.title()) + "\n" + chunkContent;
            List<Map<String, Object>> services = services(combined, document);
            metadata.put("services", services);
            metadata.put("service_name", services.isEmpty() ? null : services.getFirst().get("name"));
            metadata.put("severity", severity(combined, document));
            metadata.put("signals", signals(combined));
            metadata.put("mitigations", keywordSignals(combined, Map.of(
                    "rollback", List.of("rollback", "roll back", "revert"),
                    "disable_feature_flag", List.of("disable flag", "feature flag", "kill switch"),
                    "scale_up", List.of("scale up", "increase capacity", "add replicas"),
                    "drain_queue", List.of("drain queue", "queue drain"),
                    "circuit_breaker", List.of("circuit breaker", "open circuit"),
                    "retry_cap", List.of("cap retries", "retry limit", "backoff"))));
            metadata.put("root_cause_indicators", keywordSignals(combined, Map.of(
                    "retry_storm", List.of("retry storm", "retry amplification", "amplifying"),
                    "saturation", List.of("saturation", "cpu", "memory pressure", "connection pool"),
                    "bad_deploy", List.of("deploy", "release", "regression"),
                    "dependency_failure", List.of("upstream", "downstream", "dependency"),
                    "data_hotspot", List.of("hot partition", "hotspot", "contention"),
                    "deadlock", List.of("deadlock", "lock wait"))));
            metadata.put("entities", entities(combined));
            metadata.put("source_fields", document.sourceFields() == null ? Map.of() : document.sourceFields());
            metadata.put("has_root_cause", containsAny(combined, "root cause", "caused by", "because", "due to"));
            metadata.put("has_mitigation", containsAny(combined, "mitigation", "mitigated", "rollback", "workaround", "fixed", "resolved"));
            metadata.put("has_customer_impact", containsAny(combined, "customer", "impact", "outage", "degraded", "unavailable"));
            metadata.put("source_type", document.source().value());
            metadata.put("source_url", document.sourceUrl());
            metadata.put("external_id", document.externalId());
            metadata.put("chunk_index", chunkIndex);
            metadata.put("chunk_count", chunkCount);
            metadata.put("chunk_strategy", "structure-aware-paragraph-window");
            metadata.put("extraction_method", "deterministic-source-taxonomy");
            metadata.put("metadata_version", 2);
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize memory metadata", ex);
        }
    }

    public double qualityScore(MemorySource source, String content, Double requestedImportance) {
        double score = requestedImportance == null ? 1.0 : requestedImportance;
        if (containsAny(content, "root cause", "caused by", "due to")) {
            score += 0.15;
        }
        if (containsAny(content, "mitigation", "rollback", "workaround", "fixed", "resolved")) {
            score += 0.15;
        }
        if (containsAny(content, "customer", "impact", "outage", "degraded")) {
            score += 0.08;
        }
        if (source == MemorySource.RUNBOOK || source == MemorySource.GITHUB_RUNBOOK || source == MemorySource.POSTMORTEM) {
            score += 0.05;
        }
        return Math.min(2.0, score);
    }

    public String contentHash(MemorySource source, String externalId, int chunkIndex, String content) {
        String normalized = source.value() + "|" + (externalId == null ? "" : externalId) + "|" + chunkIndex + "|" + normalize(content);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (byte value : digest) {
                builder.append(String.format("%02x", value));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JVM", ex);
        }
    }

    static String normalize(String content) {
        return content == null ? "" : content.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private List<Map<String, Object>> services(String content, IngestionDocument document) {
        Map<String, GlassboxProperties.ServiceDefinition> configured = properties.taxonomy() == null
                || properties.taxonomy().services() == null ? Map.of() : properties.taxonomy().services();
        List<Map<String, Object>> matches = new ArrayList<>();
        configured.forEach((name, definition) -> {
            ServiceMatch match = serviceMatch(name, definition, content, document);
            if (match.confidence() > 0.0) {
                Map<String, Object> value = new LinkedHashMap<>();
                value.put("name", name);
                value.put("confidence", match.confidence());
                value.put("matched_alias", match.alias());
                value.put("owners", nullToList(definition.owners()));
                value.put("dependencies", nullToList(definition.dependencies()));
                matches.add(value);
            }
        });
        matches.sort(Comparator.comparing(match -> -Double.parseDouble(String.valueOf(match.get("confidence")))));
        return matches;
    }

    private ServiceMatch serviceMatch(String name, GlassboxProperties.ServiceDefinition definition, String content, IngestionDocument document) {
        String lower = content.toLowerCase(Locale.ROOT);
        Set<String> aliases = new LinkedHashSet<>();
        aliases.add(name);
        aliases.addAll(nullToList(definition.aliases()));
        for (String alias : aliases) {
            if (alias == null || alias.isBlank()) {
                continue;
            }
            String normalizedAlias = alias.toLowerCase(Locale.ROOT);
            if (document.sourceFields() != null && document.sourceFields().values().stream()
                    .anyMatch(value -> String.valueOf(value).toLowerCase(Locale.ROOT).contains(normalizedAlias))) {
                return new ServiceMatch(alias, 0.98);
            }
            if (lower.matches("(?s).*\\b" + Pattern.quote(normalizedAlias) + "\\b.*")) {
                return new ServiceMatch(alias, alias.equalsIgnoreCase(name) ? 0.92 : 0.95);
            }
            if (lower.contains(normalizedAlias)) {
                return new ServiceMatch(alias, 0.78);
            }
        }
        return new ServiceMatch(null, 0.0);
    }

    private Map<String, Object> severity(String content, IngestionDocument document) {
        Object sourceSeverity = document.sourceFields() == null ? null : firstPresent(document.sourceFields(), "severity", "impact", "priority", "urgency");
        if (sourceSeverity != null && !String.valueOf(sourceSeverity).isBlank()) {
            return Map.of("value", normalizeSeverity(String.valueOf(sourceSeverity)), "confidence", 0.98, "source", "source_field");
        }
        var matcher = SEVERITY_PATTERN.matcher(content);
        if (matcher.find()) {
            return Map.of("value", normalizeSeverity(matcher.group()), "confidence", 0.95, "source", "pattern");
        }
        if (containsAny(content, "outage", "unavailable", "data loss")) {
            return Map.of("value", "P1", "confidence", 0.55, "source", "keyword_inference");
        }
        Map<String, Object> empty = new LinkedHashMap<>();
        empty.put("value", null);
        empty.put("confidence", 0.0);
        empty.put("source", "none");
        return empty;
    }

    private Map<String, Object> signals(String content) {
        Map<String, Object> signals = new LinkedHashMap<>();
        signals.put("http_statuses", HTTP_PATTERN.matcher(content).results().map(match -> match.group(1)).distinct().toList());
        signals.put("exceptions", EXCEPTION_PATTERN.matcher(content).results().map(match -> match.group(1)).distinct().toList());
        signals.put("kubernetes", KUBERNETES_PATTERN.matcher(content).results().map(match -> match.group()).distinct().toList());
        signals.put("latency", containsAny(content, "latency", "p95", "p99", "slow"));
        signals.put("timeouts", containsAny(content, "timeout", "timed out", "deadline exceeded"));
        signals.put("throttling", containsAny(content, "throttle", "rate limit", "429"));
        signals.put("retries", containsAny(content, "retry", "retries", "backoff"));
        return signals;
    }

    private Map<String, Object> entities(String content) {
        Map<String, Object> entities = new LinkedHashMap<>();
        entities.put("regions", REGION_PATTERN.matcher(content).results().map(match -> match.group().toLowerCase(Locale.ROOT)).distinct().toList());
        entities.put("commit_shas", COMMIT_PATTERN.matcher(content).results().map(match -> match.group()).limit(10).toList());
        entities.put("deploy_versions", DEPLOY_PATTERN.matcher(content).results().map(match -> match.group()).distinct().limit(10).toList());
        entities.put("aws_arns", ARN_PATTERN.matcher(content).results().map(match -> match.group()).limit(10).toList());
        entities.put("urls", URL_PATTERN.matcher(content).results().map(match -> match.group()).limit(10).toList());
        entities.put("mentions", MENTION_PATTERN.matcher(content).results()
                .map(match -> match.group(1) == null ? match.group(2) : match.group(1))
                .distinct()
                .limit(20)
                .toList());
        return entities;
    }

    private static List<String> keywordSignals(String content, Map<String, List<String>> catalog) {
        String lower = content.toLowerCase(Locale.ROOT);
        return catalog.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(lower::contains))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
    }

    private static boolean containsAny(String content, String... needles) {
        String lower = content.toLowerCase(Locale.ROOT);
        for (String needle : needles) {
            if (lower.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static Object firstPresent(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            if (map.containsKey(key)) {
                return map.get(key);
            }
        }
        return null;
    }

    private static String normalizeSeverity(String value) {
        return value.toUpperCase(Locale.ROOT).replace(" ", "").replace("-", "");
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static List<String> nullToList(List<String> values) {
        return values == null ? List.of() : values;
    }

    private record ServiceMatch(String alias, double confidence) {
    }
}

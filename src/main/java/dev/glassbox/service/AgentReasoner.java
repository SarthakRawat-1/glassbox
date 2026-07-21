package dev.glassbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.api.dto.AgentDecisionDetailsResponse;
import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.domain.SemanticMemory;
import dev.glassbox.domain.WorkingMemory;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AgentReasoner {

    private static final Logger log = LoggerFactory.getLogger(AgentReasoner.class);
    private static final Pattern URL_HOST_PATTERN = Pattern.compile("\\b(?:https?://)?([a-z0-9][a-z0-9.-]*\\.[a-z]{2,})(?:/([^\\s?#]*))?", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATH_PATTERN = Pattern.compile("(?<!\\w)/(?:[A-Za-z0-9._~-]+/)*[A-Za-z0-9._~-]+");
    private static final Pattern METADATA_SERVICE_PATTERN = Pattern.compile("\"service_name\"\\s*:\\s*\"([^\"]+)\"|\"name\"\\s*:\\s*\"([^\"]+)\"");
    private static final Set<String> STOP_SERVICE_TOKENS = Set.of(
            "api", "app", "www", "com", "net", "org", "io", "dev", "v1", "v2", "v3", "rest", "graphql",
            "users", "user", "latest", "public", "private", "internal", "external", "docs", "blog"
    );
    private static final List<String> OPERATIONAL_SERVICE_TERMS = List.of(
            "booking", "bookings", "calendar", "availability", "webhook", "webhooks", "gateway", "database",
            "worker", "queue", "scheduler", "billing", "payment", "payments", "checkout", "auth", "login",
            "notification", "notifications", "email", "integration", "integrations", "api"
    );

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private final ObjectProvider<ToolCallbackProvider> toolCallbackProviders;
    private final CockroachMemoryTools memoryTools;
    private final ObjectMapper objectMapper;
    private final DecisionQualityGuard decisionQualityGuard;
    private final GlassboxProperties properties;

    public AgentReasoner(
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
            ObjectProvider<ToolCallbackProvider> toolCallbackProviders,
            CockroachMemoryTools memoryTools,
            ObjectMapper objectMapper,
            DecisionQualityGuard decisionQualityGuard,
            GlassboxProperties properties
    ) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
        this.toolCallbackProviders = toolCallbackProviders;
        this.memoryTools = memoryTools;
        this.objectMapper = objectMapper;
        this.decisionQualityGuard = decisionQualityGuard;
        this.properties = properties;
    }

    public AgentReasoning reason(String engineerMessage, List<SemanticMemory> semanticMemory, List<WorkingMemory> recentMemory) {
        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        if (builder != null) {
            try {
                ChatClient.ChatClientRequestSpec request = builder.build()
                        .prompt()
                        .system("""
                                You are Glassbox, an incident-response copilot. Return only valid JSON matching this shape:
                                {
                                  "summary": "one sentence",
                                  "recommendedAction": "specific immediate action",
                                  "actionType": "INVESTIGATE|MITIGATE|ESCALATE|ROLLBACK|COMMUNICATE|WAIT_AND_MONITOR",
                                  "confidence": 0.0,
                                  "severityAssessment": "P0|P1|P2|P3|UNKNOWN",
                                  "likelyServices": ["service"],
                                  "evidence": [{"memoryId": "uuid", "source": "source", "title": "title", "whyRelevant": "short reason"}],
                                  "nextChecks": ["check"],
                                  "risks": ["risk"],
                                  "missingInformation": ["missing fact"],
                                  "escalation": {"needed": true, "reason": "why"}
                                }
                                Cite only memory IDs present in the prompt. If evidence is weak, lower confidence and list missing information.
                                Use the retrieved memory already present in the prompt as your primary evidence.
                        """)
                        .user(prompt(engineerMessage, semanticMemory, recentMemory));
                if (properties.bedrock().chatToolsEnabled() && memoryTools != null) {
                    request = request
                            .tools(memoryTools)
                            .toolCallbacks(toolCallbackProviders.stream().toArray(ToolCallbackProvider[]::new));
                }
                String content = request.call().content();
                AgentDecisionDetailsResponse decision = parseOrFallback(content, engineerMessage, semanticMemory, recentMemory);
                decision = decisionQualityGuard.validate(decision, semanticMemory);
                return toReasoning(decision);
            } catch (RuntimeException ex) {
                log.warn("agent_reasoning_model_failed_falling_back memories={} recent_turns={}", semanticMemory.size(), recentMemory.size(), ex);
            }
        }
        return toReasoning(decisionQualityGuard.validate(localDecision(engineerMessage, semanticMemory, recentMemory), semanticMemory));
    }

    private static String prompt(String engineerMessage, List<SemanticMemory> semanticMemory, List<WorkingMemory> recentMemory) {
        String semantic = semanticMemory.stream()
                .map(memory -> "- " + memory.id() + " [" + memory.source().value() + "] " + memory.content())
                .collect(java.util.stream.Collectors.joining("\n"));
        String working = recentMemory.stream()
                .map(memory -> "- " + memory.role().value() + ": " + memory.content())
                .collect(java.util.stream.Collectors.joining("\n"));
        return """
                Engineer message:
                %s

                Retrieved semantic memory:
                %s

                Recent working memory:
                %s
                """.formatted(engineerMessage, semantic, working);
    }

    private static String firstLine(String content) {
        if (content == null || content.isBlank()) {
            return "No action returned by the model.";
        }
        return content.lines().findFirst().orElse(content).trim();
    }

    private AgentDecisionDetailsResponse parseOrFallback(String content, String message, List<SemanticMemory> semanticMemory, List<WorkingMemory> recentMemory) {
        try {
            AgentDecisionDetailsResponse parsed = objectMapper.readValue(extractJson(content), AgentDecisionDetailsResponse.class);
            return parsed == null ? localDecision(message, semanticMemory, recentMemory) : parsed;
        } catch (Exception ex) {
            return localDecision(message, semanticMemory, recentMemory);
        }
    }

    private static String extractJson(String content) {
        if (content == null || content.isBlank()) {
            return "{}";
        }
        String trimmed = content.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    private AgentReasoning toReasoning(AgentDecisionDetailsResponse decision) {
        String reasoning = """
                %s Confidence %.2f. Severity %s. Evidence: %s. Next checks: %s. Risks: %s.
                """.formatted(
                decision.summary(),
                decision.confidence(),
                decision.severityAssessment(),
                decision.evidence().stream()
                        .map(evidence -> evidence.memoryId() + " [" + evidence.source() + "] (" + evidence.whyRelevant() + ")")
                        .collect(java.util.stream.Collectors.joining("; ")),
                String.join("; ", decision.nextChecks()),
                decision.risks().isEmpty() ? "none identified" : String.join("; ", decision.risks())
        ).trim();
        return new AgentReasoning(decision.recommendedAction(), reasoning, decision, serializeDecision(decision));
    }

    private String serializeDecision(AgentDecisionDetailsResponse decision) {
        try {
            return objectMapper.writeValueAsString(decision);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static AgentDecisionDetailsResponse localDecision(String message, List<SemanticMemory> semanticMemory, List<WorkingMemory> recentMemory) {
        String action = classifyAction(message);
        String actionType = classifyActionType(message, action);
        String severity = severity(message);
        List<String> services = services(message, semanticMemory);
        List<AgentDecisionDetailsResponse.Evidence> evidence = semanticMemory.stream()
                .limit(5)
                .map(memory -> new AgentDecisionDetailsResponse.Evidence(
                        memory.id(),
                        memory.source().value(),
                        memory.title(),
                        evidenceReason(message, memory)
                ))
                .toList();
        List<String> nextChecks = nextChecks(message, services);
        List<String> risks = risks(actionType);
        List<String> missing = missingInformation(message, recentMemory, semanticMemory);
        boolean escalate = "P0".equals(severity) || "P1".equals(severity) || message.toLowerCase(Locale.ROOT).contains("customer");
        String summary = "Analyzed " + semanticMemory.size() + " long-term memories and " + recentMemory.size()
                + " recent turns for the reported incident symptoms.";
        double confidence = Math.min(0.9, 0.42 + (semanticMemory.size() * 0.08) + (evidence.isEmpty() ? 0 : 0.15));
        return new AgentDecisionDetailsResponse(
                summary,
                action,
                actionType,
                confidence,
                severity,
                services,
                evidence,
                nextChecks,
                risks,
                missing,
                new AgentDecisionDetailsResponse.Escalation(escalate, escalate ? "Severity or customer-impacting language warrants explicit incident coordination." : "No escalation trigger detected.")
        );
    }

    private static String classifyAction(String message) {
        String lower = message.toLowerCase();
        if (containsAny(lower, "retry", "retries", "queue", "backlog", "saturation", "cpu", "database")) {
            return "Cap retry amplification, protect the primary user path, and disable non-critical work before adding capacity or widening timeouts.";
        }
        if (lower.contains("latency") || lower.contains("timeout")) {
            return "Check recent deploys, saturation metrics, and upstream timeout rates before widening retries.";
        }
        if (lower.contains("error") || lower.contains("500")) {
            return "Inspect error budget burn, correlate 5xx spikes with logs, and isolate the failing dependency.";
        }
        return "Gather scope, timeline, customer impact, and recent changes before taking mitigations.";
    }

    private static String classifyActionType(String message, String action) {
        String lower = (message + " " + action).toLowerCase(Locale.ROOT);
        if (lower.contains("rollback")) {
            return "ROLLBACK";
        }
        if (lower.contains("escalat") || lower.contains("sev") || lower.contains("p0") || lower.contains("p1")) {
            return "ESCALATE";
        }
        if (lower.contains("status") || lower.contains("customer") || lower.contains("comms")) {
            return "COMMUNICATE";
        }
        if (containsAny(lower, "mitigat", "timeout", "retry", "retries", "queue", "backlog", "saturation", "cpu", "database", "disable", "cap")) {
            return "MITIGATE";
        }
        return "INVESTIGATE";
    }

    private static String severity(String message) {
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("p0") || lower.contains("sev0") || lower.contains("sev1") || lower.contains("outage")) {
            return "P0";
        }
        if (lower.contains("p1") || lower.contains("major") || lower.contains("customer")) {
            return "P1";
        }
        if (lower.contains("p2") || containsAny(lower, "latency", "500", "502", "error", "retry", "retries", "queue", "backlog", "cpu", "database")) {
            return "P2";
        }
        if (lower.contains("p3")) {
            return "P3";
        }
        return "UNKNOWN";
    }

    private static List<String> services(String message, List<SemanticMemory> semanticMemory) {
        String combined = (message + "\n" + semanticMemory.stream()
                .map(memory -> String.join("\n",
                        safe(memory.title()),
                        safe(memory.sourceUrl()),
                        safe(memory.content()),
                        safe(memory.metadata())))
                .collect(java.util.stream.Collectors.joining("\n"))).toLowerCase(Locale.ROOT);
        LinkedHashSet<String> primaryServices = new LinkedHashSet<>();
        LinkedHashSet<String> supportingServices = new LinkedHashSet<>();
        addEndpointServices(message, primaryServices);
        for (String candidate : OPERATIONAL_SERVICE_TERMS) {
            if (containsToken(message.toLowerCase(Locale.ROOT), candidate)) {
                addServiceToken(candidate, primaryServices);
            }
        }
        semanticMemory.stream().limit(5).forEach(memory -> {
            addMetadataServices(memory.metadata(), supportingServices);
            addEndpointServices(String.join("\n", safe(memory.title()), safe(memory.sourceUrl()), safe(memory.content())), supportingServices);
        });
        for (String candidate : OPERATIONAL_SERVICE_TERMS) {
            if (containsToken(combined, candidate)) {
                addServiceToken(candidate, supportingServices);
            }
        }
        LinkedHashSet<String> services = new LinkedHashSet<>();
        services.addAll(primaryServices);
        services.addAll(supportingServices);
        return services.isEmpty() ? List.of("affected API or dependency") : services.stream().limit(5).toList();
    }

    private static void addEndpointServices(String text, Set<String> services) {
        String value = safe(text).toLowerCase(Locale.ROOT);
        var urlMatcher = URL_HOST_PATTERN.matcher(value);
        while (urlMatcher.find()) {
            String host = urlMatcher.group(1);
            String path = urlMatcher.group(2);
            addHostTokens(host, services);
            addPathTokens(path, services);
        }
        var pathMatcher = PATH_PATTERN.matcher(value);
        while (pathMatcher.find()) {
            addPathTokens(pathMatcher.group(), services);
        }
    }

    private static void addHostTokens(String host, Set<String> services) {
        if (host == null || host.isBlank()) {
            return;
        }
        String[] labels = host.split("\\.");
        int serviceLabelCount = Math.max(0, labels.length - 2);
        for (int i = 0; i < serviceLabelCount; i++) {
            addServiceToken(labels[i], services);
        }
    }

    private static void addPathTokens(String path, Set<String> services) {
        if (path == null || path.isBlank()) {
            return;
        }
        for (String token : path.split("/")) {
            addServiceToken(token, services);
        }
    }

    private static void addMetadataServices(String metadata, Set<String> services) {
        var matcher = METADATA_SERVICE_PATTERN.matcher(safe(metadata));
        while (matcher.find()) {
            addServiceToken(matcher.group(1) == null ? matcher.group(2) : matcher.group(1), services);
        }
    }

    private static void addServiceToken(String token, Set<String> services) {
        String normalized = normalizeServiceName(token);
        if (normalized.length() < 3 || STOP_SERVICE_TOKENS.contains(normalized)) {
            return;
        }
        services.add(normalized);
        if (normalized.endsWith("s") && normalized.length() > 4) {
            services.add(normalized.substring(0, normalized.length() - 1) + " api");
        }
    }

    private static String normalizeServiceName(String value) {
        return safe(value)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private static boolean containsToken(String content, String token) {
        return Pattern.compile("\\b" + Pattern.quote(token.toLowerCase(Locale.ROOT)) + "\\b").matcher(content).find();
    }

    private static String evidenceReason(String message, SemanticMemory memory) {
        String lower = (message + " " + memory.content()).toLowerCase(Locale.ROOT);
        if (containsAny(lower, "retry", "retries", "queue", "backlog", "cpu", "database")) {
            return "Matches retry, queue, or saturation signals in the current incident.";
        }
        if (lower.contains("latency") || lower.contains("timeout")) {
            return "Matches latency or timeout symptoms in the current incident.";
        }
        if (lower.contains("rollback") || lower.contains("deploy")) {
            return "Contains deploy or rollback context relevant to mitigation planning.";
        }
        if (lower.contains("500") || lower.contains("error")) {
            return "Matches error-rate symptoms and dependency isolation guidance.";
        }
        return "Retrieved as related operational memory for this incident.";
    }

    private static List<String> nextChecks(String message, List<String> services) {
        String lower = message.toLowerCase(Locale.ROOT);
        List<String> checks = new ArrayList<>();
        checks.add("Confirm customer impact, start time, and affected regions.");
        checks.add("Compare recent deploys and config changes for " + String.join(", ", services) + ".");
        if (containsAny(lower, "retry", "retries")) {
            checks.add("Cap gateway retries and check whether retries are amplifying upstream or database load.");
        }
        if (containsAny(lower, "queue", "backlog", "webhook")) {
            checks.add("Protect the primary user path first, then monitor queue depth and pause non-critical retry workers if needed.");
        }
        if (containsAny(lower, "cpu", "database", "saturation")) {
            checks.add("Check database connection pools, slow queries, lock waits, and whether API retry fanout is driving elevated CPU.");
        }
        if (lower.contains("latency") || lower.contains("timeout")) {
            checks.add("Break down p95/p99 latency by dependency, region, and endpoint.");
        }
        if (containsAny(lower, "500", "502", "error")) {
            checks.add("Correlate 5xx spikes with logs, traces, and upstream dependency errors.");
        }
        return checks;
    }

    private static List<String> risks(String actionType) {
        if ("ROLLBACK".equals(actionType)) {
            return List.of("Rollback may revert unrelated fixes; verify data migrations and compatibility before execution.");
        }
        if ("MITIGATE".equals(actionType)) {
            return List.of("Increasing retries or timeouts can amplify load if the dependency is already saturated.",
                    "Pausing secondary work can delay webhooks or notifications; communicate degraded behavior clearly.");
        }
        return List.of();
    }

    private static boolean containsAny(String content, String... needles) {
        for (String needle : needles) {
            if (content.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> missingInformation(String message, List<WorkingMemory> recentMemory, List<SemanticMemory> semanticMemory) {
        List<String> missing = new ArrayList<>();
        String lower = message.toLowerCase(Locale.ROOT);
        if (!lower.contains("region")) {
            missing.add("affected regions");
        }
        if (!lower.contains("customer") && !lower.contains("impact")) {
            missing.add("customer impact");
        }
        if (recentMemory.isEmpty()) {
            missing.add("prior conversation context");
        }
        if (semanticMemory.isEmpty()) {
            missing.add("supporting runbook or prior incident evidence");
        }
        return missing;
    }

    private static String snippet(String content) {
        return content.length() <= 180 ? content : content.substring(0, 177) + "...";
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    public record AgentReasoning(
            String actionTaken,
            String reasoning,
            AgentDecisionDetailsResponse decision,
            String decisionPayload
    ) {
    }
}

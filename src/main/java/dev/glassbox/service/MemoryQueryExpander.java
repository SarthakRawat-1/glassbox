package dev.glassbox.service;

import dev.glassbox.domain.MemorySearchIntent;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class MemoryQueryExpander {

    private static final Pattern SIGNAL_TOKEN = Pattern.compile("\\b[a-zA-Z][a-zA-Z0-9_-]{2,}\\b|\\b[45]\\d{2}\\b");

    public ExpandedMemoryQuery expand(String query) {
        String normalized = query == null ? "" : query.trim();
        MemorySearchIntent intent = classify(normalized);
        Set<String> variants = new LinkedHashSet<>();
        variants.add(normalized);
        variants.add(incidentSummary(normalized, intent));
        variants.add(signalTokens(normalized));
        return new ExpandedMemoryQuery(normalized, variants.stream().filter(value -> !value.isBlank()).toList(), intent);
    }

    private static MemorySearchIntent classify(String query) {
        String lower = query.toLowerCase(Locale.ROOT);
        if (lower.contains("runbook") || lower.contains("what should") || lower.contains("mitigate") || lower.contains("action")) {
            return MemorySearchIntent.ACTION;
        }
        if (lower.contains("happened before") || lower.contains("similar") || lower.contains("previous") || lower.contains("postmortem")) {
            return MemorySearchIntent.PRIOR_INCIDENT;
        }
        if (lower.contains("bug") || lower.contains("issue") || lower.contains("github") || lower.contains("regression")) {
            return MemorySearchIntent.KNOWN_BUG;
        }
        return MemorySearchIntent.GENERAL;
    }

    private static String incidentSummary(String query, MemorySearchIntent intent) {
        return switch (intent) {
            case ACTION -> "incident response runbook mitigation steps for " + query;
            case PRIOR_INCIDENT -> "past incident postmortem root cause and resolution for " + query;
            case KNOWN_BUG -> "known bug GitHub issue resolution workaround for " + query;
            case GENERAL -> "incident symptoms root cause mitigation customer impact " + query;
        };
    }

    private static String signalTokens(String query) {
        java.util.ArrayList<String> tokens = new java.util.ArrayList<>();
        var matcher = SIGNAL_TOKEN.matcher(query);
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return String.join(" ", tokens);
    }

    public record ExpandedMemoryQuery(String original, List<String> variants, MemorySearchIntent intent) {
    }
}

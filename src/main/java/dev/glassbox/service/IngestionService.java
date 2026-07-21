package dev.glassbox.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.api.dto.IngestMemoryRequest;
import dev.glassbox.domain.MemorySource;
import dev.glassbox.domain.SemanticMemory;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient;

@Service
public class IngestionService {

    private final MemoryService memoryService;
    private final IngestionPipeline ingestionPipeline;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public IngestionService(
            MemoryService memoryService,
            IngestionPipeline ingestionPipeline,
            ObjectMapper objectMapper,
            RestClient.Builder restClientBuilder
    ) {
        this.memoryService = memoryService;
        this.ingestionPipeline = ingestionPipeline;
        this.objectMapper = objectMapper;
        this.restClient = restClientBuilder
                .defaultHeader("User-Agent", "glassbox-incident-memory")
                .build();
    }

    public List<SemanticMemory> ingest(IngestMemoryRequest request) {
        return switch (request.source()) {
            case GITHUB_ISSUE -> ingestGithubIssues(request);
            case GITHUB_RUNBOOK -> ingestGithubRunbooks(request);
            case STATUSPAGE_INCIDENT -> ingestStatuspageIncidents(request);
            case SLACK_EXPORT -> ingestSlackExport(request);
            case POSTMORTEM -> ingestDocument(new IngestionDocument(MemorySource.POSTMORTEM, titleOrDefault(request, "Postmortem"),
                    resolveContent(request), request.url(), request.url(), request.importanceScore()));
            case RUNBOOK -> ingestDocument(new IngestionDocument(MemorySource.RUNBOOK, titleOrDefault(request, "Runbook"),
                    requireContent(request.content(), "runbook content"), request.url(), request.url(), request.importanceScore()));
            case PAST_INCIDENT -> ingestDocument(new IngestionDocument(MemorySource.PAST_INCIDENT, titleOrDefault(request, "Past incident"),
                    requireContent(request.content(), "past incident content"), request.url(), request.url(), request.importanceScore()));
        };
    }

    private List<SemanticMemory> ingestGithubIssues(IngestMemoryRequest request) {
        String repository = requireContent(request.repository(), "repository in owner/name form");
        RepositoryPath path = RepositoryPath.parse(repository);
        int limit = request.limit() == null ? 20 : Math.min(Math.max(request.limit(), 1), 100);
        int candidates = Math.min(100, Math.max(limit * 3, limit));
        List<Map<String, Object>> issues = githubGet(URI.create("https://api.github.com/repos/%s/%s/issues?state=closed&sort=updated&direction=desc&per_page=%d"
                        .formatted(encodePathSegment(path.owner()), encodePathSegment(path.name()), candidates)))
                .body(new ParameterizedTypeReference<>() {
                });
        if (issues == null) {
            return List.of();
        }
        return issues.stream()
                .filter(issue -> !issue.containsKey("pull_request"))
                .sorted(Comparator.comparingInt(IngestionService::issueRelevanceScore).reversed())
                .limit(limit)
                .flatMap(issue -> ingestDocument(new IngestionDocument(
                        MemorySource.GITHUB_ISSUE,
                        "#" + issue.get("number") + " " + issue.get("title"),
                        githubIssueText(repository, issue, topResolutionComment(issue)),
                        String.valueOf(issue.getOrDefault("html_url", "")),
                        repository + "#" + issue.get("number"),
                        request.importanceScore(),
                        sourceFields(
                                "repository", repository,
                                "issue_number", issue.getOrDefault("number", ""),
                                "state", issue.getOrDefault("state", ""),
                                "labels", issueLabels(issue),
                                "ingestion_rank_score", issueRelevanceScore(issue),
                                "closed_at", issue.getOrDefault("closed_at", ""),
                                "created_at", issue.getOrDefault("created_at", ""))
                )).stream())
                .toList();
    }

    private List<SemanticMemory> ingestGithubRunbooks(IngestMemoryRequest request) {
        String repository = requireContent(request.repository(), "repository in owner/name form");
        RepositoryPath repositoryPath = RepositoryPath.parse(repository);
        String path = request.path() == null || request.path().isBlank() ? "docs" : request.path();
        int limit = request.limit() == null ? 25 : Math.min(Math.max(request.limit(), 1), 100);
        return githubMarkdownFiles(repositoryPath, path, limit).stream()
                .flatMap(file -> ingestDocument(new IngestionDocument(
                        MemorySource.GITHUB_RUNBOOK,
                        file.path(),
                        file.content(),
                        file.htmlUrl(),
                        repository + ":" + file.path(),
                        request.importanceScore(),
                        sourceFields(
                                "repository", repository,
                                "path", file.path(),
                                "doc_kind", runbookKind(file.path(), file.content()))
                )).stream())
                .toList();
    }

    private List<SemanticMemory> ingestStatuspageIncidents(IngestMemoryRequest request) {
        String statusUrl = requireContent(request.url(), "Statuspage URL");
        Map<String, Object> response = fetchJson(statuspageIncidentsUrl(statusUrl))
                .or(() -> fetchJson(openStatusFeedUrl(statusUrl)))
                .orElse(Map.of());
        List<Map<String, Object>> incidents = listValue(response.get("incidents"));
        int limit = request.limit() == null ? 20 : Math.min(Math.max(request.limit(), 1), 100);
        if (!incidents.isEmpty()) {
            return incidents.stream()
                    .limit(limit)
                    .flatMap(incident -> ingestDocument(new IngestionDocument(
                            MemorySource.STATUSPAGE_INCIDENT,
                            String.valueOf(incident.getOrDefault("name", "Statuspage incident")),
                            statuspageIncidentText(incident),
                            String.valueOf(incident.getOrDefault("shortlink", request.url())),
                            String.valueOf(incident.getOrDefault("id", "")),
                            request.importanceScore(),
                            sourceFields(
                                    "provider", "statuspage",
                                    "status", incident.getOrDefault("status", ""),
                                    "impact", incident.getOrDefault("impact", ""),
                                    "components", statuspageComponents(incident),
                                    "created_at", incident.getOrDefault("created_at", ""),
                                    "resolved_at", incident.getOrDefault("resolved_at", ""))
                    )).stream())
                    .toList();
        }

        List<Map<String, Object>> statusReports = firstListValue(response, "statusReports", "status_reports", "reports");
        return statusReports.stream()
                .limit(limit)
                .flatMap(report -> ingestDocument(new IngestionDocument(
                        MemorySource.STATUSPAGE_INCIDENT,
                        stringValue(report, "title", "name", "OpenStatus report"),
                        openStatusReportText(report),
                        stringValue(report, "url", "shortlink", request.url()),
                        String.valueOf(report.getOrDefault("id", "")),
                        request.importanceScore(),
                        sourceFields(
                                "provider", "openstatus",
                                "status", stringValue(report, "status", "state", ""),
                                "impact", openStatusImpact(report),
                                "components", openStatusComponents(report),
                                "created_at", stringValue(report, "createdAt", "created_at", "date", ""),
                                "resolved_at", stringValue(report, "resolvedAt", "resolved_at", ""))
                )).stream())
                .toList();
    }

    private List<SemanticMemory> ingestSlackExport(IngestMemoryRequest request) {
        String raw = requireContent(request.content(), "Slack export JSON or pasted transcript");
        List<SlackMessage> messages = parseSlackMessages(raw);
        String transcript = messages.isEmpty() ? raw : slackTranscript(messages);
        String title = request.path() == null || request.path().isBlank() ? "Slack incident export" : request.path();
        return ingestDocument(new IngestionDocument(
                MemorySource.SLACK_EXPORT,
                title,
                transcript,
                request.url(),
                "slack:" + title,
                request.importanceScore(),
                sourceFields(
                        "channel", title,
                        "message_count", messages.size(),
                        "thread_count", messages.stream().map(SlackMessage::thread).filter(value -> !value.isBlank()).distinct().count(),
                        "users", messages.stream().map(SlackMessage::user).distinct().limit(50).toList())
        ));
    }

    private List<GithubMarkdownFile> githubMarkdownFiles(RepositoryPath repository, String path, int limit) {
        List<GithubMarkdownFile> files = new ArrayList<>();
        try {
            collectGithubMarkdown(repository, path, files, limit);
        } catch (HttpClientErrorException.Forbidden ex) {
            throw new IllegalArgumentException("GitHub refused the request with 403. This usually means API rate limit, blocked unauthenticated access, or a private repository. Try again later or configure a GitHub token for ingestion.", ex);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new IllegalArgumentException("GitHub path not found: %s/%s".formatted(repository.fullName(), trimSlashes(path)), ex);
        }
        return files;
    }

    private void collectGithubMarkdown(RepositoryPath repository, String path, List<GithubMarkdownFile> files, int limit) {
        if (files.size() >= limit) {
            return;
        }
        Object response = githubGet(githubContentsUri(repository, path))
                .body(Object.class);
        if (response instanceof List<?> entries) {
            for (Object entry : entries) {
                if (files.size() >= limit) {
                    return;
                }
                Map<String, Object> map = mapValue(entry);
                String type = String.valueOf(map.getOrDefault("type", ""));
                String childPath = String.valueOf(map.getOrDefault("path", ""));
                if ("dir".equals(type) && looksLikeRunbookDirectory(childPath)) {
                    collectGithubMarkdown(repository, childPath, files, limit);
                } else if ("file".equals(type) && isMarkdown(childPath)) {
                    files.add(fetchGithubMarkdownFile(repository, childPath, String.valueOf(map.getOrDefault("html_url", ""))));
                }
            }
        } else {
            Map<String, Object> map = mapValue(response);
            String filePath = String.valueOf(map.getOrDefault("path", path));
            if (isMarkdown(filePath)) {
                files.add(fetchGithubMarkdownFile(repository, filePath, String.valueOf(map.getOrDefault("html_url", ""))));
            }
        }
    }

    private GithubMarkdownFile fetchGithubMarkdownFile(RepositoryPath repository, String path, String htmlUrl) {
        String raw = githubGet(githubContentsUri(repository, path), "application/vnd.github.raw+json")
                .body(String.class);
        return new GithubMarkdownFile(path, htmlUrl, raw == null ? "" : raw);
    }

    private static URI githubContentsUri(RepositoryPath repository, String path) {
        return URI.create("https://api.github.com/repos/%s/%s/contents/%s".formatted(
                encodePathSegment(repository.owner()),
                encodePathSegment(repository.name()),
                encodePath(trimSlashes(path))));
    }

    private RestClient.ResponseSpec githubGet(URI uri) {
        return githubGet(uri, null);
    }

    private RestClient.ResponseSpec githubGet(URI uri, String accept) {
        RestClient.RequestHeadersSpec<?> spec = restClient.get()
                .uri(uri)
                .header("X-GitHub-Api-Version", "2022-11-28");
        if (accept != null && !accept.isBlank()) {
            spec = spec.header("Accept", accept);
        }
        String token = githubToken();
        if (!token.isBlank()) {
            spec = spec.header("Authorization", "Bearer " + token);
        }
        return spec.retrieve();
    }

    private List<SemanticMemory> ingestDocument(IngestionDocument document) {
        return ingestionPipeline.process(document).stream()
                .map(memoryService::ingest)
                .toList();
    }

    private Optional<Map<String, Object>> fetchJson(String url) {
        try {
            Map<String, Object> response = restClient.get()
                    .uri(URI.create(url))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            return response == null ? Optional.empty() : Optional.of(response);
        } catch (RestClientException ex) {
            return Optional.empty();
        }
    }

    private Optional<Map<String, Object>> topResolutionComment(Map<String, Object> issue) {
        Object commentsUrl = issue.get("comments_url");
        if (commentsUrl == null || commentsUrl.toString().isBlank()) {
            return Optional.empty();
        }
        List<Map<String, Object>> comments = githubGet(URI.create(commentsUrl.toString()))
                .body(new ParameterizedTypeReference<>() {
                });
        if (comments == null || comments.isEmpty()) {
            return Optional.empty();
        }
        return comments.stream()
                .filter(comment -> looksLikeResolution(String.valueOf(comment.getOrDefault("body", ""))))
                .max(Comparator.comparing(IngestionService::commentCreatedAt))
                .or(() -> comments.stream().max(Comparator.comparing(IngestionService::commentCreatedAt)));
    }

    private String resolveContent(IngestMemoryRequest request) {
        if (request.content() != null && !request.content().isBlank()) {
            return request.content();
        }
        String url = requireContent(request.url(), "postmortem URL or pasted content");
        String html = restClient.get().uri(URI.create(url)).retrieve().body(String.class);
        return cleanText(html == null ? "" : html);
    }

    private static String githubIssueText(String repository, Map<String, Object> issue, Optional<Map<String, Object>> resolutionComment) {
        String resolution = resolutionComment
                .map(comment -> "\nTop resolution comment:\n%s\n".formatted(comment.getOrDefault("body", "")))
                .orElse("\nTop resolution comment: none found\n");
        return """
                GitHub issue from %s
                #%s %s

                %s
                %s
                """.formatted(repository, issue.get("number"), issue.get("title"), issue.getOrDefault("body", ""), resolution);
    }

    private static boolean looksLikeResolution(String body) {
        String normalized = body.toLowerCase();
        return normalized.contains("fixed")
                || normalized.contains("resolved")
                || normalized.contains("mitigated")
                || normalized.contains("root cause")
                || normalized.contains("workaround")
                || normalized.contains("closed by")
                || normalized.contains("rollback")
                || normalized.contains("roll back");
    }

    private static int issueRelevanceScore(Map<String, Object> issue) {
        String title = String.valueOf(issue.getOrDefault("title", ""));
        String body = String.valueOf(issue.getOrDefault("body", ""));
        String labels = String.join(" ", issueLabels(issue));
        String combined = (labels + "\n" + title + "\n" + body).toLowerCase();
        int score = 0;
        score += weightedContains(combined, 8, "incident", "outage", "sev", "p0", "p1");
        score += weightedContains(combined, 6, "bug", "regression", "broken", "fail", "error", "exception");
        score += weightedContains(combined, 5, "timeout", "latency", "502", "500", "rate limit", "gateway");
        score += weightedContains(combined, 4, "fixed", "resolved", "workaround", "rollback", "revert");
        score += weightedContains(combined, 2, "booking", "api", "webhook", "availability", "calendar");
        return score;
    }

    private static int weightedContains(String content, int weight, String... needles) {
        int score = 0;
        for (String needle : needles) {
            if (content.contains(needle)) {
                score += weight;
            }
        }
        return score;
    }

    private static OffsetDateTime commentCreatedAt(Map<String, Object> comment) {
        Object createdAt = comment.get("created_at");
        if (createdAt == null || createdAt.toString().isBlank()) {
            return OffsetDateTime.MIN;
        }
        return OffsetDateTime.parse(createdAt.toString().replace("Z", "+00:00"));
    }

    private static String cleanText(String html) {
        return html.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?s)<[^>]*>", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private List<SlackMessage> parseSlackMessages(String raw) {
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof List<?> list) {
                return list.stream().map(IngestionService::slackMessage).flatMap(Optional::stream).toList();
            }
            Map<String, Object> map = mapValue(parsed);
            Object messages = map.get("messages");
            if (messages instanceof List<?> list) {
                return list.stream().map(IngestionService::slackMessage).flatMap(Optional::stream).toList();
            }
        } catch (Exception ignored) {
            return List.of();
        }
        return List.of();
    }

    private static String slackTranscript(List<SlackMessage> messages) {
        return messages.stream()
                .sorted(Comparator.comparing(SlackMessage::timestamp))
                .map(message -> "[%s] %s: %s".formatted(message.timestamp(), message.user(), message.text()))
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    private static Optional<SlackMessage> slackMessage(Object value) {
        Map<String, Object> map = mapValue(value);
        String text = String.valueOf(map.getOrDefault("text", "")).trim();
        if (text.isBlank() || map.containsKey("subtype")) {
            return Optional.empty();
        }
        String timestamp = String.valueOf(map.getOrDefault("ts", map.getOrDefault("timestamp", "")));
        String user = String.valueOf(map.getOrDefault("user", map.getOrDefault("username", "unknown")));
        String thread = String.valueOf(map.getOrDefault("thread_ts", ""));
        return Optional.of(new SlackMessage(timestamp, user, text, thread));
    }

    private static String statuspageIncidentText(Map<String, Object> incident) {
        String updates = listValue(incident.get("incident_updates")).stream()
                .sorted(Comparator.comparing(update -> String.valueOf(update.getOrDefault("display_at", update.getOrDefault("created_at", "")))))
                .map(update -> "- %s [%s] %s".formatted(
                        update.getOrDefault("display_at", update.getOrDefault("created_at", "")),
                        update.getOrDefault("status", ""),
                        update.getOrDefault("body", "")))
                .collect(java.util.stream.Collectors.joining("\n"));
        return """
                Statuspage incident: %s
                Status: %s
                Impact: %s
                Created: %s
                Resolved: %s

                Updates:
                %s
                """.formatted(
                incident.getOrDefault("name", ""),
                incident.getOrDefault("status", ""),
                incident.getOrDefault("impact", ""),
                incident.getOrDefault("created_at", ""),
                incident.getOrDefault("resolved_at", ""),
                updates);
    }

    private static String openStatusReportText(Map<String, Object> report) {
        String updates = firstListValue(report, "updates", "statusReportUpdates", "status_report_updates").stream()
                .sorted(Comparator.comparing(update -> stringValue(update, "date", "occurredAt", "occurred_at", "createdAt", "created_at", "")))
                .map(update -> "- %s [%s] %s".formatted(
                        stringValue(update, "date", "occurredAt", "occurred_at", "createdAt", "created_at", ""),
                        stringValue(update, "status", "state", ""),
                        stringValue(update, "message", "body", "description", "")))
                .collect(java.util.stream.Collectors.joining("\n"));
        return """
                OpenStatus report: %s
                Status: %s
                Impact: %s
                Created: %s
                Resolved: %s
                Components: %s

                Updates:
                %s
                """.formatted(
                stringValue(report, "title", "name", ""),
                stringValue(report, "status", "state", ""),
                openStatusImpact(report),
                stringValue(report, "createdAt", "created_at", "date", ""),
                stringValue(report, "resolvedAt", "resolved_at", ""),
                String.join(", ", openStatusComponents(report)),
                updates);
    }

    private static String statuspageIncidentsUrl(String url) {
        String trimmed = url.trim();
        if (trimmed.endsWith("/api/v2/incidents.json") || trimmed.endsWith("/api/v2/incidents/unresolved.json")) {
            return trimmed;
        }
        return trimTrailingSlash(trimmed) + "/api/v2/incidents.json";
    }

    private static String openStatusFeedUrl(String url) {
        String trimmed = url.trim();
        int queryIndex = trimmed.indexOf('?');
        if (queryIndex >= 0) {
            trimmed = trimmed.substring(0, queryIndex);
        }
        int eventsIndex = trimmed.indexOf("/events");
        if (eventsIndex >= 0) {
            trimmed = trimmed.substring(0, eventsIndex);
        }
        if (trimmed.endsWith("/feed/json")) {
            return trimmed;
        }
        return trimTrailingSlash(trimmed) + "/feed/json";
    }

    private static boolean looksLikeRunbookDirectory(String path) {
        String lower = path.toLowerCase();
        return lower.contains("doc") || lower.contains("runbook") || lower.contains("incident") || lower.contains("ops");
    }

    private static boolean isMarkdown(String path) {
        String lower = path.toLowerCase();
        return lower.endsWith(".md") || lower.endsWith(".mdx") || lower.endsWith(".markdown");
    }

    private static String trimSlashes(String value) {
        return value.replaceAll("^/+", "").replaceAll("/+$", "");
    }

    private static String encodePath(String path) {
        if (path == null || path.isBlank()) {
            return "";
        }
        return java.util.Arrays.stream(path.split("/"))
                .map(IngestionService::encodePathSegment)
                .collect(java.util.stream.Collectors.joining("/"));
    }

    private static String encodePathSegment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String githubToken() {
        String token = System.getenv("GITHUB_TOKEN");
        if (token == null || token.isBlank()) {
            token = System.getProperty("GITHUB_TOKEN", "");
        }
        return token == null ? "" : token.trim();
    }

    private static String trimTrailingSlash(String value) {
        return value.replaceAll("/+$", "");
    }

    private static Map<String, Object> mapValue(Object value) {
        if (value instanceof Map<?, ?> rawMap) {
            Map<String, Object> map = new LinkedHashMap<>();
            rawMap.forEach((key, val) -> map.put(String.valueOf(key), val));
            return map;
        }
        return Map.of();
    }

    private static List<Map<String, Object>> listValue(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(IngestionService::mapValue).toList();
        }
        return List.of();
    }

    private static List<Map<String, Object>> firstListValue(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            List<Map<String, Object>> values = listValue(map.get(key));
            if (!values.isEmpty()) {
                return values;
            }
        }
        return List.of();
    }

    private static Map<String, Object> sourceFields(Object... pairs) {
        Map<String, Object> fields = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length - 1; i += 2) {
            fields.put(String.valueOf(pairs[i]), pairs[i + 1]);
        }
        return fields;
    }

    private static List<String> issueLabels(Map<String, Object> issue) {
        return listValue(issue.get("labels")).stream()
                .map(label -> String.valueOf(label.getOrDefault("name", "")))
                .filter(value -> !value.isBlank())
                .toList();
    }

    private static List<String> statuspageComponents(Map<String, Object> incident) {
        List<String> fromIncident = listValue(incident.get("components")).stream()
                .map(component -> String.valueOf(component.getOrDefault("name", "")))
                .filter(value -> !value.isBlank())
                .toList();
        if (!fromIncident.isEmpty()) {
            return fromIncident;
        }
        return listValue(incident.get("incident_updates")).stream()
                .flatMap(update -> listValue(update.get("affected_components")).stream())
                .map(component -> String.valueOf(component.getOrDefault("name", "")))
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
    }

    private static List<String> openStatusComponents(Map<String, Object> report) {
        return firstListValue(report, "pageComponents", "page_components", "components", "monitors").stream()
                .map(component -> stringValue(component, "name", "title", "id", ""))
                .filter(value -> !value.isBlank())
                .distinct()
                .toList();
    }

    private static String openStatusImpact(Map<String, Object> report) {
        return firstListValue(report, "pageComponents", "page_components", "components").stream()
                .map(component -> stringValue(component, "impact", "status", "state", ""))
                .filter(value -> !value.isBlank())
                .findFirst()
                .orElse(stringValue(report, "impact", "severity", ""));
    }

    private static String stringValue(Map<String, Object> map, String firstKey, String secondKey, String fallback) {
        return stringValue(map, firstKey, secondKey, null, null, fallback);
    }

    private static String stringValue(Map<String, Object> map, String firstKey, String secondKey, String thirdKey, String fallback) {
        return stringValue(map, firstKey, secondKey, thirdKey, null, fallback);
    }

    private static String stringValue(Map<String, Object> map, String firstKey, String secondKey, String thirdKey, String fourthKey, String fallback) {
        return stringValue(map, firstKey, secondKey, thirdKey, fourthKey, null, fallback);
    }

    private static String stringValue(Map<String, Object> map, String firstKey, String secondKey, String thirdKey, String fourthKey, String fifthKey, String fallback) {
        for (String key : new String[] {firstKey, secondKey, thirdKey, fourthKey, fifthKey}) {
            if (key != null && map.containsKey(key) && map.get(key) != null) {
                String value = String.valueOf(map.get(key));
                if (!value.isBlank()) {
                    return value;
                }
            }
        }
        return fallback;
    }

    private static String runbookKind(String path, String content) {
        String lower = (path + "\n" + content).toLowerCase();
        if (lower.contains("rollback") || lower.contains("revert")) {
            return "rollback";
        }
        if (lower.contains("escalation") || lower.contains("incident commander")) {
            return "escalation";
        }
        if (lower.contains("runbook")) {
            return "runbook";
        }
        return "docs";
    }

    private static String requireContent(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing " + field);
        }
        return value;
    }

    private static String titleOrDefault(IngestMemoryRequest request, String fallback) {
        if (request.repository() != null && !request.repository().isBlank()) {
            return request.repository();
        }
        if (request.url() != null && !request.url().isBlank()) {
            return request.url();
        }
        String content = request.content();
        if (content == null || content.isBlank()) {
            return fallback;
        }
        String firstLine = content.lines().findFirst().orElse(fallback).trim();
        return firstLine.length() > 120 ? firstLine.substring(0, 120) : firstLine;
    }

    private record RepositoryPath(String owner, String name) {
        String fullName() {
            return owner + "/" + name;
        }

        static RepositoryPath parse(String repository) {
            String[] parts = repository.split("/", 2);
            if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                throw new IllegalArgumentException("GitHub repository must be in owner/name form");
            }
            return new RepositoryPath(parts[0], parts[1]);
        }
    }

    private record GithubMarkdownFile(String path, String htmlUrl, String content) {
    }

    private record SlackMessage(String timestamp, String user, String text, String thread) {
    }
}

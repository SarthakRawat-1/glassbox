package dev.glassbox.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import dev.glassbox.api.dto.IngestMemoryRequest;
import dev.glassbox.domain.MemorySource;
import dev.glassbox.domain.SemanticMemory;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.config.GlassboxProperties;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class IngestionServiceTest {

    @Test
    void githubIngestionIncludesTopResolutionComment() {
        MemoryService memoryService = mock(MemoryService.class);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper objectMapper = new ObjectMapper();
        IngestionPipeline pipeline = new IngestionPipeline(new MemoryChunker(), new MemoryMetadataExtractor(objectMapper, properties()));
        IngestionService service = new IngestionService(memoryService, pipeline, objectMapper, builder);
        when(memoryService.ingest(any(IngestionChunk.class))).thenAnswer(invocation -> {
            IngestionChunk chunk = invocation.getArgument(0);
            return new SemanticMemory(UUID.randomUUID(), chunk.content(), chunk.source(), chunk.importanceScore(),
                    chunk.parentDocumentId(), chunk.chunkIndex(), chunk.sourceUrl(), chunk.externalId(),
                    chunk.title(), chunk.contentHash(), chunk.metadata(), OffsetDateTime.now(), null, 0.0);
        });
        server.expect(requestTo("https://api.github.com/repos/acme/api/issues?state=closed&sort=updated&direction=desc&per_page=3"))
                .andRespond(withSuccess("""
                        [
                          {
                            "number": 41,
                            "title": "Documentation typo",
                            "body": "Fix small copy issue.",
                            "comments_url": "https://api.github.com/repos/acme/api/issues/41/comments",
                            "labels": [{"name": "docs"}]
                          },
                          {
                            "number": 42,
                            "title": "Checkout 500s",
                            "body": "Customers saw errors after deploy.",
                            "comments_url": "https://api.github.com/repos/acme/api/issues/42/comments",
                            "labels": [{"name": "bug"}]
                          },
                          {
                            "number": 43,
                            "title": "Pull request item",
                            "body": "Should be ignored.",
                            "pull_request": {},
                            "comments_url": "https://api.github.com/repos/acme/api/issues/43/comments",
                            "labels": [{"name": "bug"}]
                          }
                        ]
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/acme/api/issues/42/comments"))
                .andRespond(withSuccess("""
                        [
                          {"body": "Still investigating.", "created_at": "2026-07-18T01:00:00Z"},
                          {"body": "Root cause found and fixed by rollback.", "created_at": "2026-07-18T02:00:00Z"}
                        ]
                        """, MediaType.APPLICATION_JSON));

        var result = service.ingest(new IngestMemoryRequest(MemorySource.GITHUB_ISSUE, null, null, "acme/api", null, 1, 1.0));

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().content()).contains("Top resolution comment");
        assertThat(result.getFirst().content()).contains("Root cause found and fixed by rollback.");
        assertThat(result.getFirst().externalId()).isEqualTo("acme/api#42");
        assertThat(result.getFirst().metadata()).contains("\"ingestion_rank_score\"");
        server.verify();
    }

    @Test
    void statuspageIngestionFallsBackToOpenStatusFeed() {
        MemoryService memoryService = mock(MemoryService.class);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper objectMapper = new ObjectMapper();
        IngestionPipeline pipeline = new IngestionPipeline(new MemoryChunker(), new MemoryMetadataExtractor(objectMapper, properties()));
        IngestionService service = new IngestionService(memoryService, pipeline, objectMapper, builder);

        when(memoryService.ingest(any(IngestionChunk.class))).thenAnswer(invocation -> {
            IngestionChunk chunk = invocation.getArgument(0);
            return new SemanticMemory(UUID.randomUUID(), chunk.content(), chunk.source(), chunk.importanceScore(),
                    chunk.parentDocumentId(), chunk.chunkIndex(), chunk.sourceUrl(), chunk.externalId(),
                    chunk.title(), chunk.contentHash(), chunk.metadata(), OffsetDateTime.now(), null, 0.0);
        });
        server.expect(requestTo("https://status.cal.com/api/v2/incidents.json"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo("https://status.cal.com/feed/json"))
                .andRespond(withSuccess("""
                        {
                          "statusReports": [
                            {
                              "id": "sr_gateway_timeouts",
                              "title": "Degraded Service - Gateway Timeouts",
                              "status": "resolved",
                              "url": "https://status.cal.com/events/report/sr_gateway_timeouts",
                              "date": "2026-06-25T16:53:00Z",
                              "pageComponents": [
                                {"id": "api", "name": "API", "impact": "degraded_performance"}
                              ],
                              "updates": [
                                {
                                  "status": "investigating",
                                  "message": "We are investigating reports of Gateway timeouts affecting our service.",
                                  "date": "2026-06-25T16:53:00Z"
                                },
                                {
                                  "status": "resolved",
                                  "message": "The Gateway timeout issue has been fully resolved.",
                                  "date": "2026-06-25T17:21:00Z"
                                }
                              ]
                            }
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        var result = service.ingest(new IngestMemoryRequest(MemorySource.STATUSPAGE_INCIDENT, null, "https://status.cal.com", null, null, 10, 1.0));

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().content()).contains("OpenStatus report: Degraded Service - Gateway Timeouts");
        assertThat(result.getFirst().content()).contains("Gateway timeouts affecting our service");
        assertThat(result.getFirst().metadata()).contains("\"provider\":\"openstatus\"");
        assertThat(result.getFirst().sourceUrl()).isEqualTo("https://status.cal.com/events/report/sr_gateway_timeouts");
        server.verify();
    }

    @Test
    void githubRunbookIngestionEncodesNextjsRoutePathSegments() {
        MemoryService memoryService = mock(MemoryService.class);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ObjectMapper objectMapper = new ObjectMapper();
        IngestionPipeline pipeline = new IngestionPipeline(new MemoryChunker(), new MemoryMetadataExtractor(objectMapper, properties()));
        IngestionService service = new IngestionService(memoryService, pipeline, objectMapper, builder);

        when(memoryService.ingest(any(IngestionChunk.class))).thenAnswer(invocation -> {
            IngestionChunk chunk = invocation.getArgument(0);
            return new SemanticMemory(UUID.randomUUID(), chunk.content(), chunk.source(), chunk.importanceScore(),
                    chunk.parentDocumentId(), chunk.chunkIndex(), chunk.sourceUrl(), chunk.externalId(),
                    chunk.title(), chunk.contentHash(), chunk.metadata(), OffsetDateTime.now(), null, 0.0);
        });
        server.expect(requestTo("https://api.github.com/repos/calcom/cal.com/contents/apps/docs"))
                .andRespond(withSuccess("""
                        [
                          {
                            "type": "dir",
                            "path": "apps/docs/app/[...mdxPath]"
                          }
                        ]
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/calcom/cal.com/contents/apps/docs/app/%5B...mdxPath%5D"))
                .andRespond(withSuccess("""
                        [
                          {
                            "type": "file",
                            "path": "apps/docs/app/[...mdxPath]/page.mdx",
                            "html_url": "https://github.com/calcom/cal.com/blob/main/apps/docs/app/[...mdxPath]/page.mdx"
                          }
                        ]
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.github.com/repos/calcom/cal.com/contents/apps/docs/app/%5B...mdxPath%5D/page.mdx"))
                .andRespond(withSuccess("# Booking API docs\\n\\nRetry booking creation after gateway timeouts.", MediaType.TEXT_PLAIN));

        var result = service.ingest(new IngestMemoryRequest(MemorySource.GITHUB_RUNBOOK, null, null, "calcom/cal.com", "apps/docs", 10, 1.0));

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().title()).isEqualTo("apps/docs/app/[...mdxPath]/page.mdx");
        assertThat(result.getFirst().content()).contains("Booking API docs");
        server.verify();
    }

    private static GlassboxProperties properties() {
        return new GlassboxProperties(
                new GlassboxProperties.Security("dev-only-change-me-dev-only-change-me", 480),
                new GlassboxProperties.Redis(false, "glassbox", 1440, 60, 20, 60, 180),
                new GlassboxProperties.Cors(java.util.List.of("http://localhost:3000")),
                new GlassboxProperties.Memory(5, 10, 1),
                new GlassboxProperties.Bedrock("amazon.titan-embed-text-v2:0", 1024, false, false),
                new GlassboxProperties.Ollama("http://localhost:11434", "qwen3-embedding:0.6b", 1024, false),
                new GlassboxProperties.Taxonomy(java.util.Map.of(
                        "checkout", new GlassboxProperties.ServiceDefinition(java.util.List.of("checkout-api", "cart"), java.util.List.of("commerce"), java.util.List.of("payments")),
                        "payments", new GlassboxProperties.ServiceDefinition(java.util.List.of("payment-gateway", "stripe"), java.util.List.of("payments"), java.util.List.of("billing")))),
                new GlassboxProperties.Mcp("https://cockroachlabs.cloud/mcp", "", "", false)
        );
    }
}

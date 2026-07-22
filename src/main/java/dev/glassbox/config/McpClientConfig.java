package dev.glassbox.config;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.springframework.ai.mcp.McpToolFilter;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
@ConditionalOnProperty(prefix = "glassbox.mcp", name = "enabled", havingValue = "true")
public class McpClientConfig {

    @Bean
    McpSyncClient cockroachCloudMcpClient(GlassboxProperties properties) {
        GlassboxProperties.Mcp mcp = properties.mcp();
        if (!StringUtils.hasText(mcp.clusterId())) {
            throw new IllegalStateException("COCKROACH_MCP_CLUSTER_ID is required when COCKROACH_MCP_ENABLED=true");
        }
        if (!StringUtils.hasText(mcp.apiKey())) {
            throw new IllegalStateException("COCKROACH_MCP_API_KEY is required for server-side CockroachDB Cloud MCP access");
        }

        String clusterId = mcp.clusterId().trim();
        String apiKey = mcp.apiKey().trim();
        URI endpoint = URI.create(mcp.endpoint().trim());
        String baseUrl = endpoint.getScheme() + "://" + endpoint.getAuthority();
        String path = StringUtils.hasText(endpoint.getPath()) ? endpoint.getPath() : "/mcp";

        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(baseUrl)
                .endpoint(path)
                .connectTimeout(Duration.ofSeconds(20))
                .httpRequestCustomizer((builder, method, uri, body, context) -> builder
                        .header("mcp-cluster-id", clusterId)
                        .header("Authorization", "Bearer " + apiKey))
                .build();

        McpSyncClient client = McpClient.sync(transport)
                .clientInfo(new McpSchema.Implementation("glassbox", "0.1.0"))
                .requestTimeout(Duration.ofSeconds(30))
                .build();
        client.initialize();
        return client;
    }

    @Bean
    McpToolFilter cockroachReadOnlyMcpToolFilter() {
        return (connection, tool) -> {
            String searchable = (tool.name() + " " + tool.description()).toLowerCase(Locale.ROOT);
            return !searchable.contains("insert")
                    && !searchable.contains("update")
                    && !searchable.contains("delete")
                    && !searchable.contains("drop")
                    && !searchable.contains("alter")
                    && !searchable.contains("create")
                    && !searchable.contains("truncate")
                    && !searchable.contains("write");
        };
    }

    @Bean
    SyncMcpToolCallbackProvider cockroachCloudMcpToolCallbackProvider(McpToolFilter filter, McpSyncClient cockroachCloudMcpClient) {
        return new SyncMcpToolCallbackProvider(filter, List.of(cockroachCloudMcpClient));
    }
}

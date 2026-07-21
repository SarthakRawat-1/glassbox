package dev.glassbox.config;

import dev.glassbox.config.GlassboxProperties.Redis;
import dev.glassbox.domain.AuthenticatedUser;
import dev.glassbox.service.RedisRateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@ConditionalOnProperty(prefix = "glassbox.redis", name = "enabled", havingValue = "true")
public class RedisRateLimitFilter extends OncePerRequestFilter {

    private final RedisRateLimiter rateLimiter;
    private final GlassboxProperties properties;

    public RedisRateLimitFilter(RedisRateLimiter rateLimiter, GlassboxProperties properties) {
        this.rateLimiter = rateLimiter;
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        RateLimit limit = limitFor(request);
        if (!rateLimiter.allow(limit.bucket(), subject(request), limit.limit())) {
            response.setStatus(429);
            response.setContentType("application/problem+json");
            response.getWriter().write("""
                    {"title":"Too Many Requests","status":429,"detail":"Rate limit exceeded. Please retry later."}
                    """);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private RateLimit limitFor(HttpServletRequest request) {
        Redis redis = properties.redis();
        String path = request.getRequestURI();
        if (path.startsWith("/api/auth/login") || path.startsWith("/api/auth/register")) {
            return new RateLimit("auth", redis.authLimit());
        }
        if ("GET".equalsIgnoreCase(request.getMethod())) {
            return new RateLimit("read", redis.readLimit());
        }
        return new RateLimit("write", redis.writeLimit());
    }

    private static String subject(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return "user:" + user.id();
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        String raw = forwardedFor == null || forwardedFor.isBlank() ? request.getRemoteAddr() : forwardedFor.split(",")[0].trim();
        return "ip:" + sha256(raw == null ? "unknown" : raw);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JVM", ex);
        }
    }

    private record RateLimit(String bucket, long limit) {
    }
}

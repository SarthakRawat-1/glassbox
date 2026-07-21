package dev.glassbox.service;

import dev.glassbox.domain.AuditActor;
import dev.glassbox.domain.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class AuditContextResolver {

    private static final String ACTOR_ID_HEADER = "X-Glassbox-Actor-Id";
    private static final String ACTOR_TYPE_HEADER = "X-Glassbox-Actor-Type";
    private static final String REQUEST_ID_HEADER = "X-Request-Id";

    public AuditActor resolve(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            String requestId = request == null ? null : blankToNull(request.getHeader(REQUEST_ID_HEADER));
            return new AuditActor(user.email(), user.role().name().toLowerCase(java.util.Locale.ROOT), requestId);
        }
        if (request == null) {
            return AuditActor.system();
        }
        String actorId = normalize(request.getHeader(ACTOR_ID_HEADER), "anonymous-engineer");
        String actorType = normalize(request.getHeader(ACTOR_TYPE_HEADER), "engineer");
        String requestId = blankToNull(request.getHeader(REQUEST_ID_HEADER));
        return new AuditActor(actorId, actorType, requestId);
    }

    private static String normalize(String value, String fallback) {
        String normalized = blankToNull(value);
        return normalized == null ? fallback : normalized;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

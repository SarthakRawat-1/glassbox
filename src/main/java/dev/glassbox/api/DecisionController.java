package dev.glassbox.api;

import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.FeedbackRequest;
import dev.glassbox.api.dto.ReplayResponse;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.service.FeedbackService;
import dev.glassbox.service.AuditContextResolver;
import dev.glassbox.service.DecisionResponseMapper;
import dev.glassbox.service.ReplayService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/decisions")
public class DecisionController {

    private final ReplayService replayService;
    private final FeedbackService feedbackService;
    private final DecisionResponseMapper decisionResponseMapper;
    private final AuditContextResolver auditContextResolver;

    public DecisionController(
            ReplayService replayService,
            FeedbackService feedbackService,
            DecisionResponseMapper decisionResponseMapper,
            AuditContextResolver auditContextResolver
    ) {
        this.replayService = replayService;
        this.feedbackService = feedbackService;
        this.decisionResponseMapper = decisionResponseMapper;
        this.auditContextResolver = auditContextResolver;
    }

    @GetMapping("/{decisionId}/replay")
    public ReplayResponse replay(@PathVariable UUID decisionId) {
        return replayService.replay(decisionId);
    }

    @PostMapping("/{decisionId}/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public AgentDecisionResponse feedback(@PathVariable UUID decisionId, @Valid @RequestBody FeedbackRequest request, HttpServletRequest servletRequest) {
        DecisionLog decision = feedbackService.record(
                decisionId, request.verdict(), request.comment(), auditContextResolver.resolve(servletRequest));
        return decisionResponseMapper.toResponse(decision);
    }
}

package dev.glassbox.api;

import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.AuditExportResponse;
import dev.glassbox.api.dto.CreateIncidentRequest;
import dev.glassbox.api.dto.IncidentResponse;
import dev.glassbox.api.dto.IncidentTimelineResponse;
import dev.glassbox.api.dto.SendMessageRequest;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.Incident;
import dev.glassbox.service.AgentOrchestrationService;
import dev.glassbox.service.AuditContextResolver;
import dev.glassbox.service.AuditExportService;
import dev.glassbox.service.AuditPdfService;
import dev.glassbox.service.DecisionResponseMapper;
import dev.glassbox.service.IncidentService;
import dev.glassbox.service.IncidentTimelineService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {

    private final IncidentService incidentService;
    private final AgentOrchestrationService orchestrationService;
    private final AuditExportService auditExportService;
    private final AuditPdfService auditPdfService;
    private final DecisionResponseMapper decisionResponseMapper;
    private final AuditContextResolver auditContextResolver;
    private final IncidentTimelineService incidentTimelineService;

    public IncidentController(
            IncidentService incidentService,
            AgentOrchestrationService orchestrationService,
            AuditExportService auditExportService,
            AuditPdfService auditPdfService,
            DecisionResponseMapper decisionResponseMapper,
            AuditContextResolver auditContextResolver,
            IncidentTimelineService incidentTimelineService
    ) {
        this.incidentService = incidentService;
        this.orchestrationService = orchestrationService;
        this.auditExportService = auditExportService;
        this.auditPdfService = auditPdfService;
        this.decisionResponseMapper = decisionResponseMapper;
        this.auditContextResolver = auditContextResolver;
        this.incidentTimelineService = incidentTimelineService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody CreateIncidentRequest request) {
        Incident incident = incidentService.create(request.title());
        return new IncidentResponse(incident.id(), incident.title(), incident.status().value(), incident.createdAt());
    }

    @PostMapping("/{incidentId}/messages")
    public AgentDecisionResponse message(@PathVariable UUID incidentId, @Valid @RequestBody SendMessageRequest request, HttpServletRequest servletRequest) {
        DecisionLog decision = orchestrationService.handleMessage(
                incidentId, request.sessionId(), request.message(), auditContextResolver.resolve(servletRequest));
        return decisionResponseMapper.toResponse(decision);
    }

    @GetMapping("/{incidentId}/timeline")
    public IncidentTimelineResponse timeline(@PathVariable UUID incidentId) {
        return incidentTimelineService.timeline(incidentId);
    }

    @GetMapping("/{incidentId}/audit-export")
    public AuditExportResponse auditExport(@PathVariable UUID incidentId) {
        return auditExportService.export(incidentId);
    }

    @GetMapping(value = "/{incidentId}/audit-export.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> auditExportPdf(@PathVariable UUID incidentId) {
        byte[] pdf = auditPdfService.render(auditExportService.export(incidentId));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "attachment; filename=\"glassbox-audit-" + incidentId + ".pdf\"")
                .body(pdf);
    }
}

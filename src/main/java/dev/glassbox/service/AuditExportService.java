package dev.glassbox.service;

import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.AuditExportResponse;
import dev.glassbox.api.dto.AuditIntegrityResponse;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.repository.DecisionLogRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuditExportService {

    private final IncidentService incidentService;
    private final DecisionLogRepository decisionLogRepository;
    private final DecisionResponseMapper decisionResponseMapper;
    private final DecisionIntegrityService decisionIntegrityService;

    public AuditExportService(
            IncidentService incidentService,
            DecisionLogRepository decisionLogRepository,
            DecisionResponseMapper decisionResponseMapper,
            DecisionIntegrityService decisionIntegrityService
    ) {
        this.incidentService = incidentService;
        this.decisionLogRepository = decisionLogRepository;
        this.decisionResponseMapper = decisionResponseMapper;
        this.decisionIntegrityService = decisionIntegrityService;
    }

    public AuditExportResponse export(UUID incidentId) {
        incidentService.require(incidentId);
        List<DecisionLog> decisions = decisionLogRepository.findByIncident(incidentId);
        return new AuditExportResponse(
                incidentId,
                OffsetDateTime.now(),
                "Glassbox Incident Decision Audit",
                "Decision provenance, retrieval evidence, actor attribution, replay inputs, and tamper-evident SHA-256 chain",
                toIntegrityResponse(decisionIntegrityService.verify(decisions)),
                decisions.stream()
                        .map(decisionResponseMapper::toResponse)
                        .toList()
        );
    }

    private static AuditIntegrityResponse toIntegrityResponse(DecisionIntegrityService.IntegrityVerification verification) {
        return new AuditIntegrityResponse(
                verification.hashAlgorithm(),
                verification.valid(),
                verification.decisionCount(),
                verification.chainHead(),
                verification.decisions().stream()
                        .map(row -> new AuditIntegrityResponse.Decision(
                                row.decisionId(),
                                row.chainPosition(),
                                row.previousHash(),
                                row.decisionHash(),
                                row.expectedHash(),
                                row.linkageValid(),
                                row.hashValid(),
                                row.valid()
                        ))
                        .toList()
        );
    }
}

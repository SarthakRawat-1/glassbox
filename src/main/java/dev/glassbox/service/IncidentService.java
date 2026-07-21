package dev.glassbox.service;

import dev.glassbox.domain.Incident;
import dev.glassbox.repository.IncidentRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;

    public IncidentService(IncidentRepository incidentRepository) {
        this.incidentRepository = incidentRepository;
    }

    public Incident create(String title) {
        return incidentRepository.create(title);
    }

    public Incident require(UUID id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Incident not found: " + id));
    }
}

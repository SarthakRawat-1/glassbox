package dev.glassbox.api;

import dev.glassbox.api.dto.ConsolidationResponse;
import dev.glassbox.service.ConsolidationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ConsolidationService consolidationService;

    public AdminController(ConsolidationService consolidationService) {
        this.consolidationService = consolidationService;
    }

    @PostMapping("/consolidate")
    public ConsolidationResponse consolidate() {
        return consolidationService.consolidate();
    }
}

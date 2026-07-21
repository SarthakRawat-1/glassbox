package dev.glassbox.api.dto;

import dev.glassbox.domain.FeedbackVerdict;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FeedbackRequest(
        @NotNull FeedbackVerdict verdict,
        @Size(max = 4000) String comment
) {
}

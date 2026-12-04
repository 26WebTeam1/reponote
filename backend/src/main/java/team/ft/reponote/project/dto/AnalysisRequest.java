package team.ft.reponote.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AnalysisRequest(@NotNull @Positive Long projectId, @NotBlank String resultJson) {
}

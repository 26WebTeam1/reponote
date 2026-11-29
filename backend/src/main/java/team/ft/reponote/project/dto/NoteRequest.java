package team.ft.reponote.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

public record NoteRequest(
        @NotBlank @Size(max = 2000)
        @Schema(example = "Controller → Service → Repository의 역할을 정리했다.") String content
) {}

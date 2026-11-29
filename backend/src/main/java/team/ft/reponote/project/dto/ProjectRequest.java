package team.ft.reponote.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

public record ProjectRequest(
        @NotBlank @Size(max = 100)
        @Schema(example = "RepoNote") String name,
        @NotNull @Size(max = 2000)
        @Schema(example = "프로젝트를 기록하고 면접을 준비하는 서비스") String description,
        @NotBlank @Size(max = 300)
        @Pattern(regexp = "https://github\\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/?",
                 message = "https://github.com/owner/repository 형식으로 입력하세요.")
        @Schema(example = "https://github.com/example/reponote") String repositoryUrl
) {}

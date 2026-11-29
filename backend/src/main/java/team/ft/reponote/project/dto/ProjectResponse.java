package team.ft.reponote.project.dto;

import java.time.LocalDateTime;
import team.ft.reponote.project.entity.Project;

public record ProjectResponse(Long id, String name, String description,
                              String repositoryUrl, LocalDateTime createdAt) {
    public static ProjectResponse from(Project project) {
        return new ProjectResponse(project.getId(), project.getName(), project.getDescription(),
                project.getRepositoryUrl(), project.getCreatedAt());
    }
}

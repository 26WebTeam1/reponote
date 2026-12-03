package team.ft.reponote.project.dto;

import team.ft.reponote.project.entity.ProjectAnalysis;

import java.time.LocalDateTime;

public record AnalysisResponse (Long id, Long projectId, String resultJson, ProjectAnalysis.AnalysisStatus status, LocalDateTime createdAt){
    public static AnalysisResponse from(ProjectAnalysis analysis) {
        return new AnalysisResponse(
                analysis.getId(),
                analysis.getProject().getId(),
                analysis.getResultJson(),
                analysis.getStatus(),
                analysis.getCreatedAt()
        );
    }
}

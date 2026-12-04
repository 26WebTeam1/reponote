package team.ft.reponote.project.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import team.ft.reponote.project.entity.ProjectAnalysis;

import java.util.List;

public interface ProjectAnalysisRepository extends JpaRepository<ProjectAnalysis, Long> {
    List<ProjectAnalysis> findByProject_IdOrderByCreatedAtDesc(Long projectId);
}

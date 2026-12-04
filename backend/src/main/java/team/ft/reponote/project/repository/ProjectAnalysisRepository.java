package team.ft.reponote.project.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import team.ft.reponote.project.entity.ProjectAnalysis;

public interface ProjectAnalysisRepository extends JpaRepository<ProjectAnalysis, Long> {
}

package team.ft.reponote.project.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import team.ft.reponote.project.entity.Project;

public interface ProjectRepository extends JpaRepository<Project, Long> {
    List<Project> findByNameContainingIgnoreCaseOrderByIdDesc(String keyword);
    List<Project> findAllByOrderByIdDesc();
}

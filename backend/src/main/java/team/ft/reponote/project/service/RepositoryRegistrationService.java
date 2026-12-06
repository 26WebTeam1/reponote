package team.ft.reponote.project.service;

import jakarta.persistence.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.ft.reponote.project.entity.Project;
import team.ft.reponote.project.repository.ProjectRepository;
import team.ft.reponote.user.entity.User;
import team.ft.reponote.analysis.service.AnalysisJobService;
import team.ft.reponote.common.error.Problem;

@Service
public class RepositoryRegistrationService {
  private final ProjectRepository projects;
  private final AnalysisJobService jobs;
  @PersistenceContext private EntityManager entities;

  public RepositoryRegistrationService(ProjectRepository projects, AnalysisJobService jobs) {
    this.projects = projects;
    this.jobs = jobs;
  }

  @Transactional
  public String register(long userId, String name, String description, String url) {
    // Serialize imports for this user so retries cannot create duplicate projects.
    User owner = entities.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE);
    if (owner == null) throw Problem.missing();
    var existing = projects.findByUserIdAndRepositoryUrlIgnoreCase(userId, url);
    if (existing.isPresent()) return existing.get().getId().toString();
    var project = new Project(name, description, url);
    project.assignOwner(owner);
    projects.saveAndFlush(project);
    String id = project.getId().toString();
    jobs.start(userId, id);
    return id;
  }
}

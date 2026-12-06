package team.ft.reponote.project.service;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import team.ft.reponote.project.dto.WorkspaceProjectResponse;
import team.ft.reponote.project.repository.ProjectRepository;
import team.ft.reponote.analysis.repository.*;
import team.ft.reponote.user.repository.UserRepository;

@Service
public class WorkspaceProjectService {
  private final ProjectRepository projects;
  private final AnalysisRepository analyses;
  private final AnalysisJobRepository jobs;
  private final AnalysisSectionRepository sections;
  private final UserRepository users;

  public WorkspaceProjectService(ProjectRepository projects, AnalysisRepository analyses,
      AnalysisJobRepository jobs, AnalysisSectionRepository sections, UserRepository users) {
    this.projects = projects;
    this.analyses = analyses;
    this.jobs = jobs;
    this.sections = sections;
    this.users = users;
  }

  @Transactional(readOnly = true)
  public List<WorkspaceProjectResponse> list(long userId) {
    String login = users.findDataById(userId).get("login").toString();
    return projects.findByUserIdOrderByIdDesc(userId).stream().map(project -> {
      String id = project.getId().toString();
      String owner = project.toAnalysisData().get("owner_login").toString();
      var versions = analyses.findVersions(id);
      boolean complete = !versions.isEmpty() && Boolean.TRUE.equals(versions.getFirst().get("complete"));
      var job = new LinkedHashMap<>(jobs.findLatest(id));
      if (job.get("id") != null)
        job.put("sections", sections.summary(job.get("id").toString()));
      return new WorkspaceProjectResponse(id, project.getName(), owner, project.getDescription(),
          project.getRepositoryUrl(), owner.equalsIgnoreCase(login) ? "개인" : "팀",
          !versions.isEmpty(), complete, job, "violet", "image");
    }).toList();
  }
}

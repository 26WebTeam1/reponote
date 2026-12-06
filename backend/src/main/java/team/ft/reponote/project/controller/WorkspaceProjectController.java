package team.ft.reponote.project.controller;

import java.util.List;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.*;
import team.ft.reponote.auth.service.CurrentUser;
import team.ft.reponote.project.dto.WorkspaceProjectResponse;
import team.ft.reponote.project.service.WorkspaceProjectService;

@RestController
@RequestMapping("/api/workspace/projects")
public class WorkspaceProjectController {
  private final WorkspaceProjectService projects;
  private final CurrentUser current;
  public WorkspaceProjectController(WorkspaceProjectService projects, CurrentUser current) {
    this.projects = projects;
    this.current = current;
  }
  @GetMapping
  public List<WorkspaceProjectResponse> list(HttpSession session) {
    return projects.list(current.require(session));
  }
}

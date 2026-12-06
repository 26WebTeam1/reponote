package team.ft.reponote.project.controller;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import team.ft.reponote.auth.service.CurrentUser;
import team.ft.reponote.project.dto.RepositoryImportRequest;
import team.ft.reponote.project.service.RepositoryImportService;

@RestController
@RequestMapping("/api/projects/import")
public class RepositoryImportController {
  private final CurrentUser current;
  private final RepositoryImportService imports;
  public RepositoryImportController(CurrentUser current, RepositoryImportService imports) {
    this.current=current;
    this.imports=imports;
  }
  public record Result(List<String> projectIds) {}
  @PostMapping
  @ResponseStatus(HttpStatus.ACCEPTED)
  public Result register(HttpSession session,@Valid @RequestBody RepositoryImportRequest input) {
    return new Result(imports.register(current.require(session),input));
  }
}

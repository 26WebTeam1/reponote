package team.ft.reponote.project.service;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import team.ft.reponote.github.client.GitHubClient;
import team.ft.reponote.common.error.Problem;
import team.ft.reponote.project.dto.RepositoryImportRequest;

@Service
public class RepositoryImportService {
  private final GitHubClient github;
  private final RepositoryRegistrationService registrations;
  public RepositoryImportService(GitHubClient github, RepositoryRegistrationService registrations) {
    this.github = github;
    this.registrations = registrations;
  }
  public List<String> register(long userId, RepositoryImportRequest input) {
    var accessible = new HashMap<String, com.fasterxml.jackson.databind.JsonNode>();
    for (var repo : github.repositories(userId))
      accessible.put(repo.path("full_name").asText().toLowerCase(Locale.ROOT), repo);
    var selected = input.repositories().stream().map(selection -> {
      var repo = accessible.get((selection.owner()+"/"+selection.name()).toLowerCase(Locale.ROOT));
      if (repo == null) throw new Problem(HttpStatus.FORBIDDEN,"REPO_ACCESS",
          "현재 GitHub 계정으로 접근 가능한 레포를 선택해주세요.",false);
      return repo;
    }).toList();
    var ids = new LinkedHashSet<String>();
    for (var repo : selected) {
      String name = repo.path("name").asText();
      String description = repo.path("description").asText("");
      ids.add(registrations.register(userId, name.substring(0,Math.min(100,name.length())),
          description.substring(0,Math.min(2000,description.length())),
          "https://github.com/"+repo.path("full_name").asText()));
    }
    return List.copyOf(ids);
  }
}

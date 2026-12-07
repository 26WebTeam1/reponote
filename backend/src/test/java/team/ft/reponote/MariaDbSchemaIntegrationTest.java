package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import team.ft.reponote.analysis.repository.*;
import team.ft.reponote.analysis.service.AnalysisJobService;
import team.ft.reponote.github.client.GitHubClient;
import team.ft.reponote.image.repository.*;
import team.ft.reponote.project.dto.*;
import team.ft.reponote.project.repository.ProjectRepository;
import team.ft.reponote.project.service.*;
import team.ft.reponote.user.repository.UserRepository;
import team.ft.reponote.writing.repository.FeatureWritingRepository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

// Opt-in only: existing shared tables are never written. All test rows roll back.
@EnabledIfEnvironmentVariable(named = "FT2_MARIADB_TEST", matches = "true")
@SpringBootTest(properties = {
    "spring.jpa.hibernate.ddl-auto=validate", "app.analysis.worker-enabled=false"})
@Transactional
class MariaDbSchemaIntegrationTest {
  @Autowired JdbcTemplate db;
  @Autowired EntityManager entities;
  @Autowired ObjectMapper json;
  @Autowired UserRepository users;
  @Autowired ProjectRepository projects;
  @Autowired ProjectService projectService;
  @Autowired RepositoryImportService imports;
  @Autowired WorkspaceProjectService workspace;
  @Autowired AnalysisJobService jobService;
  @Autowired AnalysisJobRepository jobs;
  @Autowired AnalysisSectionRepository sections;
  @Autowired AnalysisRepository analyses;
  @Autowired ImageRepository images;
  @Autowired ImageContentRepository contents;
  @Autowired FeatureWritingRepository writings;
  @MockitoBean GitHubClient github;

  @Test
  void numericProjectsSupportImportAnalysisAndCascadeDeletion() throws Exception {
    assertThat(db.queryForObject("SELECT VERSION()", String.class)).contains("MariaDB");
    long githubId = System.currentTimeMillis();
    long userId = users.login(githubId, "schema-check", "", "unused-test-token", null, null);
    assertThat(users.login(githubId, "schema-check", "", "updated-test-token", null, null))
        .isEqualTo(userId);
    assertThat(users.findDataById(userId)).containsEntry("profile_ready", false);
    assertThat(users.findDataById(userId).get("created_at")).isNotNull();
    when(github.repositories(userId)).thenReturn(List.of(json.readTree(
        "{\"full_name\":\"schema-check/repo\",\"name\":\"repo\",\"description\":null}")));
    var selection = new RepositoryImportRequest(List.of(
        new RepositoryImportRequest.Selection("schema-check", "repo")));
    var ids = imports.register(userId, selection);
    assertThat(imports.register(userId, selection)).isEqualTo(ids);
    String projectId = ids.getFirst();
    assertThat(Long.parseLong(projectId)).isPositive();
    assertThat(projects.findById(Long.parseLong(projectId))).isPresent();
    String jobId = jobService.start(userId, projectId);
    assertThat(jobService.start(userId, projectId)).isEqualTo(jobId);
    assertThat(jobs.claim(jobId, UUID.randomUUID().toString(), Instant.now())).isTrue();
    assertThat(jobService.get(userId, jobId)).containsEntry("status", "RUNNING");
    sections.initialize(jobId);
    String analysisId = UUID.randomUUID().toString();
    analyses.insert(analysisId, projectId, jobId, "test-sha", "{}", "[]", "{}", "{}");
    jobs.complete(jobId, "test-sha");
    var card = workspace.list(userId).getFirst();
    assertThat(card.id()).isEqualTo(projectId);
    assertThat(card.complete()).isTrue();
    assertThat(card.job()).containsEntry("status", "COMPLETED");
    assertThat(analyses.findLatest(projectId)).isPresent();
    writings.write(analysisId, "feature", "note", "schema check");
    projectService.addNote(Long.parseLong(projectId), new NoteRequest("schema check"));
    String imageId = UUID.randomUUID().toString();
    images.insert(imageId, userId, projectId, "test.png", "image/png", 1, 1, 1);
    contents.insert(imageId, new byte[] {1});
    String profileId = UUID.randomUUID().toString();
    images.insert(profileId, userId, null, "profile.png", "image/png", 1, 1, 1);
    contents.insert(profileId, new byte[] {1});
    entities.flush();
    entities.clear();
    projectService.delete(Long.parseLong(projectId));
    entities.flush();
    entities.clear();
    assertThat(projects.findById(Long.parseLong(projectId))).isEmpty();
    assertThat(sections.find(jobId)).isEmpty();
    assertThat(jobs.findById(jobId)).isEmpty();
    assertThat(analyses.findById(analysisId)).isEmpty();
    assertThat(writings.findByAnalysis(analysisId)).isEmpty();
    assertThat(images.findById(imageId)).isEmpty();
    assertThat(contents.findById(imageId)).isEmpty();
    assertThat(db.queryForObject("SELECT COUNT(*) FROM ft2_project_notes WHERE project_id=?",
        Long.class, Long.parseLong(projectId))).isZero();
    assertThat(images.findById(profileId)).isPresent();
    assertThat(contents.findById(profileId)).isPresent();
    assertThat(users.findById(userId)).isPresent();
  }
}

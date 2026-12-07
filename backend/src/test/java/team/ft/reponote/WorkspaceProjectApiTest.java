package team.ft.reponote;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import team.ft.reponote.project.service.ProjectService;
import team.ft.reponote.project.dto.ProjectRequest;
import team.ft.reponote.analysis.repository.AnalysisRepository;
import team.ft.reponote.analysis.service.AnalysisJobService;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WorkspaceProjectApiTest {
  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate db;
  @Autowired ProjectService projects;
  @Autowired AnalysisJobService jobs;
  @Autowired AnalysisRepository analyses;

  @Test void returnsOwnedCardsWithAnalysisStateAndStringIds() throws Exception {
    for (long id : new long[]{801,802})
      db.update("insert into ft2_users(id,github_id,login,nickname,access_token,profile_ready,created_at) values(?,?,?,?,'unused',true,CURRENT_TIMESTAMP)",id,id,"owner"+id,"owner"+id);
    var project=projects.create(new ProjectRequest("Mine","description","https://github.com/owner801/repo"),801L);
    projects.create(new ProjectRequest("Other","description","https://github.com/owner802/repo"),802L);
    var empty=get("/api/workspace/projects").with(user("test")).sessionAttr("userId",801L);
    mvc.perform(empty).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
      .andExpect(jsonPath("$[0].id").value(project.id().toString()))
      .andExpect(jsonPath("$[0].title").value("Mine"))
      .andExpect(jsonPath("$[0].job").isMap()).andExpect(jsonPath("$[0].full").value(false));
    String id=project.id().toString();
    String job=jobs.start(801,id);
    analyses.insert("test-analysis",id,job,"test-sha","{}","[]","{}","{}");
    mvc.perform(get("/api/workspace/projects").with(user("test")).sessionAttr("userId",801L))
      .andExpect(status().isOk()).andExpect(jsonPath("$[0].full").value(true))
      .andExpect(jsonPath("$[0].complete").value(true))
      .andExpect(jsonPath("$[0].job.status").value("QUEUED"))
      .andExpect(jsonPath("$[0].job.sections").isArray());
  }
  @Test void requiresApplicationLoginSession() throws Exception {
    mvc.perform(get("/api/workspace/projects").with(user("test"))).andExpect(status().isUnauthorized());
  }
}

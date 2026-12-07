package team.ft.reponote;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import team.ft.reponote.github.client.GitHubClient;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RepositoryImportApiTest {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate db;
 @Autowired ObjectMapper json;
 @MockitoBean GitHubClient github;
 @BeforeEach void setup() throws Exception {
  db.update("insert into ft2_users(id,github_id,login,nickname,access_token,profile_ready,created_at) values(901,901,'owner','owner','unused',true,CURRENT_TIMESTAMP)");
  when(github.repositories(901)).thenReturn(List.of(json.readTree("{\"full_name\":\"owner/repo\",\"name\":\"repo\",\"description\":null}")));
 }
 @Test void registersAndQueuesOnceEvenOnRetry() throws Exception {
  String body="{\"repositories\":[{\"owner\":\"owner\",\"name\":\"repo\"}]}";
  String first=null;
  for(int i=0;i<2;i++) {
   var response=mvc.perform(post("/api/projects/import").with(user("test")).with(csrf()).sessionAttr("userId",901L)
       .contentType("application/json").content(body)).andExpect(status().isAccepted())
       .andExpect(jsonPath("$.projectIds.length()").value(1)).andReturn().getResponse().getContentAsString();
   if(first==null) first=response; else assertThat(response).isEqualTo(first);
  }
  assertThat(db.queryForObject("select count(*) from ft2_projects where user_id=901",Long.class)).isEqualTo(1);
  assertThat(db.queryForObject("select count(*) from ft2_analysis_jobs j join ft2_projects p on p.id=j.project_id where p.user_id=901 and j.status='QUEUED'",Long.class)).isEqualTo(1);
 }
 @Test void rejectsUnauthorizedRepositoryWithoutCreatingProject() throws Exception {
  mvc.perform(post("/api/projects/import").with(user("test")).with(csrf()).sessionAttr("userId",901L)
    .contentType("application/json").content("{\"repositories\":[{\"owner\":\"other\",\"name\":\"repo\"}]}"))
    .andExpect(status().isForbidden());
  assertThat(db.queryForObject("select count(*) from ft2_projects where user_id=901",Long.class)).isZero();
 }
 @Test void validatesSelectionAndRequiresSession() throws Exception {
  mvc.perform(post("/api/projects/import").with(user("test")).with(csrf()).sessionAttr("userId",901L)
    .contentType("application/json").content("{\"repositories\":[]}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/projects/import").with(user("test")).with(csrf())
    .contentType("application/json").content("{\"repositories\":[{\"owner\":\"owner\",\"name\":\"repo\"}]}"))
    .andExpect(status().isUnauthorized());
 }
}

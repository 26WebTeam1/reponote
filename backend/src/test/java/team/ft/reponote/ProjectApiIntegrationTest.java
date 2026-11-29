package team.ft.reponote;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import team.ft.reponote.project.repository.ProjectRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ProjectRepository projects;
    @Autowired JdbcTemplate db;

    @BeforeEach
    void clean() { projects.deleteAll(); }

    @Test
    void anonymousCrudSearchAndCascadeDelete() throws Exception {
        long id = create("RepoNote");
        create("Other");
        mvc.perform(get("/api/projects"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/api/projects/{id}", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("RepoNote"));
        mvc.perform(get("/api/projects").param("keyword", "repon"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(put("/api/projects/{id}", id).contentType("application/json")
                        .content(body("Changed")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Changed"));
        mvc.perform(get("/api/projects/{id}", id))
                .andExpect(jsonPath("$.name").value("Changed"));
        mvc.perform(post("/api/projects/{id}/notes", id).contentType("application/json")
                        .content("{\"content\":\"JPA relationship\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber());
        mvc.perform(get("/api/projects/{id}/notes", id))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].content").value("JPA relationship"));
        assertThat(db.queryForObject("select count(*) from project_notes where project_id=?", Long.class, id))
                .isEqualTo(1);
        mvc.perform(delete("/api/projects/{id}", id)).andExpect(status().isNoContent());
        assertThat(db.queryForObject("select count(*) from project_notes where project_id=?", Long.class, id))
                .isZero();
        mvc.perform(get("/api/projects/{id}", id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"));
    }

    @Test
    void invalidInputDoesNotWriteAndMissingProjectsReturn404() throws Exception {
        mvc.perform(post("/api/projects").contentType("application/json")
                        .content("{\"name\":\" \",\"description\":\"\",\"repositoryUrl\":\"invalid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.repositoryUrl").exists());
        assertThat(projects.count()).isZero();
        mvc.perform(post("/api/projects").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mvc.perform(get("/api/projects/not-a-number")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/projects/999999").contentType("application/json").content(body("Missing")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/projects/999999")).andExpect(status().isNotFound());
        mvc.perform(post("/api/projects/999999/notes").contentType("application/json")
                        .content("{\"content\":\"Missing parent\"}"))
                .andExpect(status().isNotFound());
        long id = create("Valid");
        mvc.perform(post("/api/projects/{id}/notes", id).contentType("application/json")
                        .content("{\"content\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void swaggerDocumentsAllCrudRoutesWithoutLogin() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/projects'].post").exists())
                .andExpect(jsonPath("$.paths['/api/projects'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/projects/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/projects/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/projects/{id}'].delete").exists());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    private long create(String name) throws Exception {
        String response = mvc.perform(post("/api/projects").contentType("application/json").content(body(name)))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        JsonNode value = json.readTree(response);
        return value.path("id").asLong();
    }

    private String body(String name) throws Exception {
        return json.writeValueAsString(java.util.Map.of("name", name, "description", "Test project",
                "repositoryUrl", "https://github.com/example/reponote"));
    }
}

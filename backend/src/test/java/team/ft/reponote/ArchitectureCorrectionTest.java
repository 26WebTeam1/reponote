package team.ft.reponote;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.client.AiAnalysis;
import team.ft.reponote.analysis.model.AnalysisSection;
import team.ft.reponote.analysis.service.AnalysisValidator;
import team.ft.reponote.common.error.Problem;
import team.ft.reponote.common.http.RemoteHttp;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.RepositorySnapshot;
import team.ft.reponote.github.dto.SourceFile;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

class ArchitectureCorrectionTest {
  private final Json json = new Json(new ObjectMapper());
  private final RepositorySnapshot snapshot = new RepositorySnapshot("sha",
      List.of(new SourceFile("file-1", "Controller.java", "class Controller {}", "blob")),
      json.read("{}"), List.of(), Map.of());

  private JsonNode graph(boolean valid) {
    var part = json.object();
    var graph = part.putObject("architecture");
    for (String id : List.of("controller", "service"))
      graph.withArray("nodes").addObject().put("id", id).put("title", id)
          .put("description", "요청 처리 구성 요소").putArray("evidenceIds").add("file-1");
    graph.withArray("edges").addObject().put("source", "controller")
        .put("target", valid ? "service" : "Service title").put("label", "요청 전달");
    part.putArray("concepts");
    part.putArray("codeExplanations");
    part.putArray("limitations");
    return part;
  }

  private JsonNode response(JsonNode part) {
    var result = json.object();
    result.putArray("choices").addObject().put("finish_reason", "stop")
        .putObject("message").put("content", json.write(part));
    return result;
  }

  @Test void identifiesInvalidEndpointAndAllowedNodeIds() throws Exception {
    assertThatThrownBy(() -> new AnalysisValidator(json)
        .validateSection(AnalysisSection.ARCHITECTURE, graph(false), snapshot))
        .isInstanceOf(Problem.class).hasMessageContaining("target=Service title")
        .hasMessageContaining("[controller, service]");
  }

  @Test void correctsDanglingEdgeWithoutDiscardingGraph() throws Exception {
    var http = spy(new RemoteHttp(json));
    doReturn(response(graph(false)), response(graph(true)))
        .when(http).send(any(HttpRequest.class), eq("AI"));
    var ai = new AiAnalysis(http, json, "https://example.com", "test", "test", true, 1000);
    var result = ai.analyse(snapshot, AnalysisSection.ARCHITECTURE, json.read("{}"));
    assertThat(result.path("architecture").path("nodes").size()).isEqualTo(2);
    assertThat(result.path("architecture").path("edges").get(0).path("target").asText()).isEqualTo("service");
    verify(http, times(2)).send(any(HttpRequest.class), eq("AI"));
  }

  @Test void stopsAfterSecondInvalidArchitecture() throws Exception {
    var http = spy(new RemoteHttp(json));
    doReturn(response(graph(false))).when(http).send(any(HttpRequest.class), eq("AI"));
    var ai = new AiAnalysis(http, json, "https://example.com", "test", "test", true, 1000);
    assertThatThrownBy(() -> ai.analyse(snapshot, AnalysisSection.ARCHITECTURE, json.read("{}")))
        .isInstanceOf(Problem.class).hasMessageContaining("아키텍처 연결 대상");
    verify(http, times(2)).send(any(HttpRequest.class), eq("AI"));
  }
}

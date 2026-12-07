package team.ft.reponote;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.client.AiAnalysis;
import team.ft.reponote.analysis.model.AnalysisSection;
import team.ft.reponote.common.error.Problem;
import team.ft.reponote.common.http.RemoteHttp;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.RepositorySnapshot;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

class ContributionCorrectionTest {
  private final Json json = new Json(new ObjectMapper());
  private final RepositorySnapshot snapshot = new RepositorySnapshot("sha", List.of(),
      json.read("{}"), List.of(), Map.of());

  private JsonNode response(String content) {
    var result = json.object();
    result.putArray("choices").addObject().put("finish_reason", "stop")
        .putObject("message").put("content", content);
    return result;
  }

  @Test void correctsInvalidContentOnceAndAllowsHonestEmptyResult() throws Exception {
    var http = spy(new RemoteHttp(json));
    doReturn(response("{}"), response("{\"contributions\":[],\"concepts\":[],\"codeExplanations\":[],\"limitations\":[\"변경 근거가 부족합니다.\"]}"))
        .when(http).send(any(HttpRequest.class), eq("AI"));
    var ai = new AiAnalysis(http,json,"https://example.com","test","test",true,1000);
    assertThat(ai.analyse(snapshot,AnalysisSection.CONTRIBUTIONS,json.read("{}")).path("contributions").isEmpty()).isTrue();
    verify(http,times(2)).send(any(HttpRequest.class),eq("AI"));
  }

  @Test void stopsAfterSecondInvalidResponse() throws Exception {
    var http = spy(new RemoteHttp(json));
    doReturn(response("{}")).when(http).send(any(HttpRequest.class), eq("AI"));
    var ai = new AiAnalysis(http,json,"https://example.com","test","test",true,1000);
    assertThatThrownBy(() -> ai.analyse(snapshot,AnalysisSection.CONTRIBUTIONS,json.read("{}")))
        .isInstanceOf(Problem.class);
    verify(http,times(2)).send(any(HttpRequest.class),eq("AI"));
  }
}

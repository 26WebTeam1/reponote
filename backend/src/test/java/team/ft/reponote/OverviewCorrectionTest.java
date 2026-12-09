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
import team.ft.reponote.github.dto.SourceFile;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

class OverviewCorrectionTest {
  private final Json json = new Json(new ObjectMapper());
  private final RepositorySnapshot snapshot = new RepositorySnapshot("sha",
      List.of(new SourceFile("file-1", "Controller.java", "class Controller {\n}\n", "blob")),
      json.read("{}"), List.of(), Map.of());

  private JsonNode response(int to) {
    var part = json.object();
    part.putObject("overview").put("purpose", "요청 처리").put("description", "요청을 처리합니다.");
    part.putArray("features").addObject().put("id", "feature").put("title", "요청 처리")
        .put("description", "입력을 확인하고 요청을 처리합니다.").put("concept", "컨트롤러")
        .putArray("evidenceIds").add("file-1");
    part.putArray("concepts").addObject().put("name", "컨트롤러").put("definition", "요청 수신")
        .put("application", "요청 처리").put("question", "역할은?").put("answer", "요청 수신");
    part.putArray("codeExplanations").addObject().put("fileId", "file-1").put("title", "요청 처리")
        .put("concept", "컨트롤러").put("text", "컨트롤러 선언").put("from", 1).put("to", to);
    part.putArray("limitations");
    var result = json.object();
    result.putArray("choices").addObject().put("finish_reason", "stop")
        .putObject("message").put("content", json.write(part));
    return result;
  }

  private String body(HttpRequest request) {
    var bytes = new java.io.ByteArrayOutputStream();
    var done = new java.util.concurrent.CompletableFuture<Void>();
    request.bodyPublisher().orElseThrow().subscribe(new java.util.concurrent.Flow.Subscriber<java.nio.ByteBuffer>() {
      public void onSubscribe(java.util.concurrent.Flow.Subscription s) { s.request(Long.MAX_VALUE); }
      public void onNext(java.nio.ByteBuffer b) { byte[] a = new byte[b.remaining()]; b.get(a); bytes.writeBytes(a); }
      public void onError(Throwable t) { done.completeExceptionally(t); }
      public void onComplete() { done.complete(null); }
    });
    done.join();
    return bytes.toString(java.nio.charset.StandardCharsets.UTF_8);
  }

  @Test void correctsOutOfBoundsLineAndSendsOriginalLineNumbers() throws Exception {
    var http = spy(new RemoteHttp(json));
    doReturn(response(4), response(2)).when(http).send(any(HttpRequest.class), eq("AI"));
    var ai = new AiAnalysis(http, json, "https://example.com", "test", "test", true, 1000);
    var result = ai.analyse(snapshot, AnalysisSection.OVERVIEW, json.read("{}"));
    assertThat(result.path("codeExplanations").get(0).path("to").asInt()).isEqualTo(2);
    var requests = org.mockito.ArgumentCaptor.forClass(HttpRequest.class);
    verify(http, times(2)).send(requests.capture(), eq("AI"));
    var request = json.read(body(requests.getAllValues().get(0)));
    var input = json.read(request.path("messages").get(1).path("content").asText());
    assertThat(input.path("files").get(0).path("lineCount").asInt()).isEqualTo(3);
    assertThat(input.path("files").get(0).path("code").asText()).isEqualTo("1 | class Controller {\n2 | }\n3 | ");
    assertThat(snapshot.files().get(0).code()).isEqualTo("class Controller {\n}\n");
    assertThat(body(requests.getAllValues().get(1))).contains("lineCount=3", "to=4");
  }

  @Test void stopsAfterTwoInvalidOverviewResponses() throws Exception {
    var http = spy(new RemoteHttp(json));
    doReturn(response(4)).when(http).send(any(HttpRequest.class), eq("AI"));
    var ai = new AiAnalysis(http, json, "https://example.com", "test", "test", true, 1000);
    assertThatThrownBy(() -> ai.analyse(snapshot, AnalysisSection.OVERVIEW, json.read("{}")))
        .isInstanceOf(Problem.class).hasMessageContaining("lineCount=3");
    verify(http, times(2)).send(any(HttpRequest.class), eq("AI"));
  }
}

package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.service.AnalysisGrounding;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.*;
import static org.assertj.core.api.Assertions.*;

class AnalysisGroundingTest {
  private final Json json = new Json(new ObjectMapper());
  private void check(String source, String label) {
    var architecture = json.read("""
        {"nodes":[{"id":"a","title":"Service","evidenceIds":["a"]},
        {"id":"b","title":"Repository","evidenceIds":["b"]}],
        "edges":[{"source":"a","target":"b","label":"call"}]}
        """);
    ((com.fasterxml.jackson.databind.node.ObjectNode)architecture.path("edges").get(0)).put("label",label);
    var snapshot = new RepositorySnapshot("sha", List.of(new SourceFile("a","src/Service.java",source,"s"),
        new SourceFile("b","src/Repository.java","interface Repository {}","t")),json.read("{}"),List.of(),Map.of());
    AnalysisGrounding.architecture(architecture,snapshot);
  }
  @Test void rejectsInventedDependencyAndIgnoresComments() {
    assertThatThrownBy(() -> check("class Service { /* Repository r; */ String x = \"Repository\"; }", "조회"))
        .hasMessageContaining("없는 Java 의존");
  }
  @Test void acceptsReferencedRepositoryAndActualCall() {
    assertThatCode(() -> check("class Service { Repository r; void run(){r.save();} }", "save() 호출"))
        .doesNotThrowAnyException();
  }
  @Test void rejectsInventedMethodOnExistingDependency() {
    assertThatThrownBy(() -> check("class Service { Repository r; void run(){r.save();} }", "findOwned() 호출"))
        .hasMessageContaining("findOwned");
  }
  @Test void detectsUncoveredChangeGroupsWithoutInventingContributions() {
    var commit = json.read("{\"sha\":\"c\",\"files\":[{\"filename\":\"src/image/service/ImageService.java\",\"patch\":\"+delete();\"},{\"filename\":\"src/analysis/client/Ai.java\",\"patch\":\"+validate();\"}]}");
    var snapshot = new RepositorySnapshot("sha", List.of(
        new SourceFile("image", "src/image/service/ImageService.java", "class ImageService {}", "a"),
        new SourceFile("ai", "src/analysis/client/Ai.java", "class Ai {}", "b")), json.read("{}"), List.of(commit), Map.of());
    var part = json.read("{\"contributions\":[{\"evidenceIds\":[\"image\"]}]}");
    assertThat(AnalysisGrounding.uncoveredGroups(part, snapshot)).containsExactly("src/analysis [ai]");
    ((com.fasterxml.jackson.databind.node.ObjectNode)part.path("contributions").get(0)).withArray("evidenceIds").add("ai");
    assertThat(AnalysisGrounding.uncoveredGroups(part, snapshot)).isEmpty();
  }

  @Test void removesOnlyUnsupportedEdgesAndDisclosesTheRemoval() {
    var part = json.read("{\"architecture\":{\"nodes\":[{\"id\":\"a\",\"title\":\"A\",\"evidenceIds\":[\"a\"]},{\"id\":\"b\",\"title\":\"B\",\"evidenceIds\":[\"b\"]}],\"edges\":[{\"source\":\"a\",\"target\":\"b\",\"label\":\"save()\"},{\"source\":\"b\",\"target\":\"a\",\"label\":\"publish()\"}]},\"limitations\":[]}");
    var snapshot = new RepositorySnapshot("sha", List.of(
        new SourceFile("a", "src/A.java", "class A { B b; void run(){ b.save(); } }", "a"),
        new SourceFile("b", "src/B.java", "class B { void save(){} }", "b")),json.read("{}"),List.of(),Map.of());
    assertThat(AnalysisGrounding.removeUnsupportedEdges(part,snapshot)).hasSize(1);
    assertThat(part.path("architecture").path("edges").size()).isEqualTo(1);
    assertThat(part.path("architecture").path("edges").get(0).path("source").asText()).isEqualTo("a");
    assertThat(part.path("limitations").get(0).asText()).contains("B → A");
  }

}

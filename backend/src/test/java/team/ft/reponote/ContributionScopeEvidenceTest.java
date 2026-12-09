package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.service.ContributionScopeEvidence;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.*;
import static org.assertj.core.api.Assertions.*;

class ContributionScopeEvidenceTest {
  private final Json json = new Json(new ObjectMapper());
  private RepositorySnapshot snapshot(String frontPatch) {
    var back = json.read("{\"sha\":\"b\",\"files\":[{\"filename\":\"backend/Image.java\",\"patch\":\"+deleteProfile()\"}]}");
    var front = json.object().put("sha", "f");
    front.putArray("files").addObject().put("filename", "frontend/View.jsx").put("patch", frontPatch);
    return new RepositorySnapshot("current", List.of(new SourceFile("back", "backend/Image.java", "class Image {}", "x"),
        new SourceFile("front", "frontend/View.jsx", "button", "y")), json.read("{}"), List.of(back, front), Map.of());
  }
  private ObjectNode payload() {
    return (ObjectNode) json.read("""
      {"contributions":[{"id":"delete","title":"사진 삭제 처리","summary":"사진 삭제를 지원합니다.",
       "technical":"백엔드 삭제 API를 추가했습니다. 프론트 화면에 삭제 버튼을 추가했습니다.",
       "commitShas":["b"],"evidenceIds":["back"]}],"limitations":[]}
      """);
  }
  @Test void preservesBackendWhileRemovingUnsupportedFrontendSentence() {
    var p = payload();
    ContributionScopeEvidence.narrowContributions(p, snapshot("+button"));
    assertThat(p.path("contributions").get(0).path("technical").asText()).isEqualTo("백엔드 삭제 API를 추가했습니다.");
    assertThat(p.path("limitations").size()).isEqualTo(1);
    var once=p.deepCopy();
    ContributionScopeEvidence.narrowContributions(p,snapshot("+button"));
    assertThat(p).isEqualTo(once);
  }
  @Test void sourcePresenceOrUncitedCommitDoesNotEstablishFrontendContribution() {
    var p=payload();
    ((ObjectNode)p.path("contributions").get(0)).withArray("evidenceIds").add("front");
    ContributionScopeEvidence.narrowContributions(p,snapshot("+button"));
    assertThat(p.path("contributions").get(0).path("technical").asText()).doesNotContain("버튼");
  }
  @Test void preservesBothOnlyWithBothCommitAndFilePairsAndNonemptyPatches() {
    var p=payload(); var c=(ObjectNode)p.path("contributions").get(0);
    c.withArray("commitShas").add("f");c.withArray("evidenceIds").add("front");
    var original=p.deepCopy();
    ContributionScopeEvidence.narrowContributions(p,snapshot("+button"));
    assertThat(p).isEqualTo(original);
    ContributionScopeEvidence.narrowContributions(p,snapshot(""));
    assertThat(c.path("technical").asText()).doesNotContain("버튼");
  }
  @Test void checksReverseDirectionAndDoesNotInventReplacementForEmptyItem() {
    var p=payload();var c=(ObjectNode)p.path("contributions").get(0);
    c.putArray("commitShas").add("f");c.putArray("evidenceIds").add("front");
    ContributionScopeEvidence.narrowContributions(p,snapshot("+button"));
    assertThat(c.path("technical").asText()).isEqualTo("프론트 화면에 삭제 버튼을 추가했습니다.");
    c.put("technical","백엔드 API 구현");
    ContributionScopeEvidence.narrowContributions(p,snapshot("+button"));
    assertThat(p.path("contributions").isEmpty()).isTrue();
    assertThat(p.path("limitations").toString()).contains("전체 저장소의 기능 부재를 뜻하지");
  }
  @Test void unfamiliarLayoutRemainsUnknown() {
    assertThat(ContributionScopeEvidence.scope("packages/widget/index.ts")).isEqualTo("unknown");
  }
  @Test void frontendProxyMayDescribeForwardingToAnExistingBackend() {
    var p=payload();var c=(ObjectNode)p.path("contributions").get(0);
    c.putArray("commitShas").add("f");c.putArray("evidenceIds").add("front");
    c.put("technical","프록시 설정으로 API 요청을 백엔드 서버로 전달하도록 구성했습니다.");
    var original=p.deepCopy();
    ContributionScopeEvidence.narrowContributions(p,snapshot("+proxy"));
    assertThat(p).isEqualTo(original);
  }
}

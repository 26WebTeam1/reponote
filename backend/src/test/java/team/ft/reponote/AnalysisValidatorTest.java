package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.service.AnalysisPayloads;
import team.ft.reponote.common.json.Json;
import com.networknt.schema.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnalysisValidatorTest {
  private final Json json = new Json(new ObjectMapper());

  private team.ft.reponote.github.dto.RepositorySnapshot snapshot() {
    return new team.ft.reponote.github.dto.RepositorySnapshot("sha", java.util.List.of(
        new team.ft.reponote.github.dto.SourceFile("file-1", "RepositoryController.java",
            "class RepositoryController {}", "blob")), json.read("{}"), java.util.List.of(), java.util.Map.of());
  }

  private com.fasterxml.jackson.databind.node.ObjectNode featurePayload(String title, String description, boolean evidence)
      throws Exception {
    var payload = new AnalysisPayloads(json).empty();
    var feature = payload.withArray("features").addObject().put("id", "feature-1")
        .put("title", title).put("description", description).put("concept", "권한 검사");
    var ids = feature.putArray("evidenceIds");
    if (evidence) ids.add("file-1");
    return payload;
  }

  @Test
  void rejectsReportInstructionsCopiedAsProductFeatures() throws Exception {
    var validator = new team.ft.reponote.analysis.service.AnalysisValidator(json);
    for (String description : java.util.List.of(
        "AI 분석을 통해 프로젝트 목적, 주요 기능별 입력·처리·저장·응답 과정과 기술의 역할을 충분히 설명합니다.",
        "실제 호출과 데이터 흐름을 architecture.nodes와 edges로 표현하며, 계층 간 연결도 코드대로 표현합니다.",
        "제공된 본인 커밋의 실제 변경에 근거해 기능별 contributions를 작성합니다.",
        "완료된 앞선 분석을 바탕으로 본인 구현과 전체 설계를 구분해 면접 어필 포인트를 작성합니다.")) {
      var payload = featurePayload("아키텍처", description, true);
      assertThatThrownBy(() -> validator.validate(payload, snapshot()))
          .isInstanceOf(team.ft.reponote.common.error.Problem.class)
          .hasMessageContaining("분석 작성 지시문");
    }
  }

  @Test
  void acceptsConcreteProductFeaturesIncludingAnalysisTools() throws Exception {
    var validator = new team.ft.reponote.analysis.service.AnalysisValidator(json);
    validator.validate(featurePayload("GitHub 저장소 등록",
        "사용자가 접근 가능한 저장소를 선택하면 서버가 권한과 중복 등록 여부를 확인하고 프로젝트를 저장합니다.", true), snapshot());
    validator.validate(featurePayload("아키텍처 시각화",
        "사용자가 구성 요소를 선택하면 연결된 코드와 설명을 표시하고, 노드 사이의 데이터 흐름을 그래프로 보여줍니다.", true), snapshot());
    assertThatThrownBy(() -> validator.validate(featurePayload("저장소 등록", "저장소를 등록합니다.", false), snapshot()))
        .isInstanceOf(team.ft.reponote.common.error.Problem.class)
        .hasMessageContaining("구현 근거 파일");
  }

  private team.ft.reponote.github.dto.RepositorySnapshot contributionSnapshot(String patch) {
    var commit = json.object().put("sha", "commit-1");
    commit.putArray("files").addObject().put("filename", "RepositoryController.java").put("patch", patch);
    return new team.ft.reponote.github.dto.RepositorySnapshot("sha", snapshot().files(),
        json.read("{}"), java.util.List.of(commit), java.util.Map.of());
  }

  private com.fasterxml.jackson.databind.node.ObjectNode contributionPayload(String summary, String technical)
      throws Exception {
    var payload = new AnalysisPayloads(json).empty();
    var item = payload.withArray("contributions").addObject().put("id", "change-1")
        .put("title", "저장소 중복 등록 방지").put("summary", summary).put("technical", technical);
    item.putArray("commitShas").add("commit-1");
    item.putArray("evidenceIds").add("file-1");
    return payload;
  }

  @Test
  void rejectsContributionInstructionsInSummaryOrTechnical() throws Exception {
    var validator = new team.ft.reponote.analysis.service.AnalysisValidator(json);
    for (String instruction : java.util.List.of(
        "본인 커밋의 실제 변경에 근거해 기능별 contributions를 작성하였습니다.",
        "구현 원리, 주요 기술, 실패 처리와 설계 이유를 심화 분석하였습니다.",
        "Contributions 를 작성했습니다.")) {
      for (boolean summary : java.util.List.of(true, false)) {
        var payload = contributionPayload(summary ? instruction : "같은 저장소를 두 번 등록하지 않도록 변경했습니다.",
            summary ? "사용자와 URL로 기존 프로젝트를 조회합니다." : instruction);
        assertThatThrownBy(() -> validator.validate(payload, contributionSnapshot("+findExisting();")))
            .hasMessageContaining("분석 작성 지시문");
      }
    }
  }

  @Test
  void requiresContributionEvidenceLinkedToCommitPatch() throws Exception {
    var validator = new team.ft.reponote.analysis.service.AnalysisValidator(json);
    var payload = contributionPayload("중복 등록을 방지했습니다.", "기존 프로젝트를 조회해 반환합니다.");
    validator.validate(payload, contributionSnapshot("+findExisting();"));
    assertThatThrownBy(() -> validator.validate(payload, contributionSnapshot("")))
        .hasMessageContaining("실제 변경과 연결");
    ((com.fasterxml.jackson.databind.node.ObjectNode) payload.path("contributions").get(0))
        .putArray("evidenceIds");
    assertThatThrownBy(() -> validator.validate(payload, contributionSnapshot("+findExisting();")))
        .hasMessageContaining("변경 근거 파일");
  }

  @Test
  void acceptsConcretePromptChangesAndEmptyContributions() throws Exception {
    var validator = new team.ft.reponote.analysis.service.AnalysisValidator(json);
    validator.validate(contributionPayload("분석 지침 복사를 막도록 프롬프트를 수정했습니다.",
        "요청 메시지에 실제 변경 파일을 참조하도록 조건을 추가했습니다."), contributionSnapshot("+prompt"));
    validator.validate(new AnalysisPayloads(json).empty(), snapshot());
    var generic = contributionPayload("중복을 방지했습니다.", "사용자별로 조회합니다.");
    ((com.fasterxml.jackson.databind.node.ObjectNode) generic.path("contributions").get(0)).put("title", "내 구현 기능");
    assertThatThrownBy(() -> validator.validate(generic, contributionSnapshot("+findExisting();")))
        .hasMessageContaining("구체적인 기능 이름");
  }

  @Test
  void packagedSchemaValidatesPayloadAndRejectsInvalidShape() throws Exception {
    var json = new Json(new ObjectMapper());
    var payloads = new AnalysisPayloads(json);
    try (var input = getClass().getResourceAsStream("/analysis.schema.json")) {
      var schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
          .getSchema(json.read(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)));
      assertThat(schema.validate(payloads.empty())).isEmpty();
      assertThat(schema.validate(json.read("{\"schemaVersion\":\"1\"}"))).isNotEmpty();
      var invalid = payloads.empty();
      invalid.putArray("features").addObject().put("id", "missing-fields");
      assertThat(schema.validate(invalid)).isNotEmpty();
    }
  }
  @Test void rejectsUnrelatedExtraCommitEvenWhenAnotherCommitMatches() throws Exception {
    var payload = contributionPayload("저장소 등록 개선", "중복 요청을 확인합니다.");
    ((com.fasterxml.jackson.databind.node.ObjectNode)payload.path("contributions").get(0))
        .withArray("commitShas").add("unrelated");
    var original = contributionSnapshot("+findExisting();");
    var unrelated = json.object().put("sha", "unrelated");
    unrelated.putArray("files").addObject().put("filename", "Other.java").put("patch", "+other();");
    var snap = new team.ft.reponote.github.dto.RepositorySnapshot("sha", original.files(), json.read("{}"),
        java.util.List.of(original.commits().get(0), unrelated), java.util.Map.of());
    assertThatThrownBy(() -> new team.ft.reponote.analysis.service.AnalysisValidator(json).validate(payload, snap))
        .hasMessageContaining("unrelated");
  }

}

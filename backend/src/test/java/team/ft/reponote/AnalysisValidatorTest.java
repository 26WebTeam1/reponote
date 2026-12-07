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
}

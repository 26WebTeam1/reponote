package team.ft.reponote.analysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.*;
import java.util.*;
import org.springframework.stereotype.Component;
import team.ft.reponote.common.error.Problem;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.RepositorySnapshot;

@Component
public class AnalysisValidator {
  // These are analysis-writing instructions, not descriptions of an implemented feature.
  // Keep valid features such as "아키텍처 시각화"; reject copied instructions rather than titles.
  private static final List<String> INSTRUCTION_FRAGMENTS = List.of(
      "주요 기능별 입력·처리·저장·응답 과정과 기술의 역할을 충분히 설명",
      "실제 호출과 데이터 흐름을 architecture.nodes와 edges로 표현",
      "제공된 본인 커밋의 실제 변경에 근거해 기능별 contributions",
      "완료된 앞선 분석을 바탕으로 본인 구현과 전체 설계를 구분",
      "아래 JSON Schema에 맞는 객체 하나만 반환",
      "commitShas에는 제공된 본인 커밋의 전체 SHA만");
  private final JsonSchema schema;
  private final AnalysisPayloads payloads;

  public AnalysisValidator(Json json) throws java.io.IOException {
    payloads = new AnalysisPayloads(json);
    try (var input = getClass().getResourceAsStream("/analysis.schema.json")) {
      schema =
          JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
              .getSchema(
                  json.read(
                      new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)));
    }
  }

  public void validateSection(
      team.ft.reponote.analysis.model.AnalysisSection section,
      JsonNode part,
      RepositorySnapshot snapshot) {
    var smallSchema =
        JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
            .getSchema(payloads.schema(section));
    var modelPart = part.deepCopy();
    if (modelPart instanceof com.fasterxml.jackson.databind.node.ObjectNode object) object.remove("reviewItems");
    if (!smallSchema.validate(modelPart).isEmpty())
      throw Problem.invalid(section.title + " 응답 형식이 올바르지 않습니다.");
    validate(payloads.merge(Map.of(section, part)), snapshot);
  }

  public void validate(JsonNode payload, RepositorySnapshot snapshot) {
    if (!schema.validate(payload).isEmpty())
      throw Problem.invalid("AI 응답이 분석 JSON Schema와 일치하지 않습니다.");
    Set<String> files = new HashSet<>();
    Map<String, Integer> lines = new HashMap<>();
    for (var file : snapshot.files()) {
      files.add(file.id());
      lines.put(file.id(), file.code().split("\n", -1).length);
    }
    Set<String> commits = new HashSet<>();
    for (var commit : snapshot.commits()) commits.add(commit.path("sha").asText());
    for (var review : payload.path("reviewItems")) {
      for (var sha : review.path("commitShas"))
        if (!commits.contains(sha.asText())) throw Problem.invalid("확인 항목의 커밋이 수집 기록에 없습니다.");
      for (var id : review.path("evidenceIds"))
        if (!files.contains(id.asText())) throw Problem.invalid("확인 항목의 파일이 수집 기록에 없습니다.");
    }
    Set<String> concepts = new HashSet<>();
    for (JsonNode concept : payload.path("concepts")) {
      if (concept.path("name").asText().isBlank() || !concepts.add(concept.path("name").asText()))
        throw Problem.invalid("개념 이름이 중복됐습니다.");
    }
    for (JsonNode range : payload.path("codeExplanations")) {
      int from = range.path("from").asInt(), to = range.path("to").asInt();
      if (!files.contains(range.path("fileId").asText())
          || from < 1
          || to < from
          || to > lines.get(range.path("fileId").asText())
          || !concepts.contains(range.path("concept").asText()))
        throw Problem.invalid("AI 코드 설명의 파일·줄 범위·개념 참조가 유효하지 않습니다: fileId="
            + range.path("fileId").asText() + ", from=" + from + ", to=" + to
            + ", lineCount=" + lines.getOrDefault(range.path("fileId").asText(), 0)
            + ", concept=" + range.path("concept").asText()
            + ", conceptDefined=" + concepts.contains(range.path("concept").asText()));
    }
    Set<String> nodeIds = uniqueIds(payload.path("architecture").path("nodes"));
    uniqueIds(payload.path("contributions"));
    uniqueIds(payload.path("features"));
    for (JsonNode feature : payload.path("features")) {
      if (feature.path("evidenceIds").isEmpty())
        throw Problem.invalid("주요 기능에 실제 구현 근거 파일이 필요합니다.");
      String description = normalize(feature.path("description").asText());
      if (INSTRUCTION_FRAGMENTS.stream().map(AnalysisValidator::normalize).anyMatch(description::contains))
        throw Problem.invalid("주요 기능에 분석 작성 지시문이 포함됐습니다. 실제 제품 동작을 다시 분석해주세요.");
    }
    for (JsonNode edge : payload.path("architecture").path("edges"))
      if (!nodeIds.contains(edge.path("source").asText())
          || !nodeIds.contains(edge.path("target").asText()))
        throw Problem.invalid("아키텍처 연결 대상이 없습니다: source=" + edge.path("source").asText()
            + ", target=" + edge.path("target").asText()
            + ". source와 target에는 다음 nodes.id만 사용할 수 있습니다: " + new TreeSet<>(nodeIds));
    AnalysisGrounding.architecture(payload.path("architecture"), snapshot);
    for (JsonNode feature : payload.path("contributions")) {
      for (String field : List.of("title", "summary", "technical")) {
        String text = normalize(feature.path(field).asText());
        if (text.isBlank()) throw Problem.invalid("내 기여의 제목·요약·기술 설명이 필요합니다.");
        if (INSTRUCTION_FRAGMENTS.stream().map(AnalysisValidator::normalize).anyMatch(text::contains)
            || text.matches(".*contributions.{0,8}작성.*")
            || text.matches(".*(구현원리|설계이유).{0,40}심화분석(하|했|합).*"))
          throw Problem.invalid("내 기여에 분석 작성 지시문이 포함됐습니다. 실제 코드 변경을 설명해주세요.");
      }
      if (Set.of("내구현기능", "내가기여한기능", "contributions")
          .contains(normalize(feature.path("title").asText())))
        throw Problem.invalid("내 기여에 구체적인 기능 이름이 필요합니다.");
      if (feature.path("evidenceIds").isEmpty())
        throw Problem.invalid("내 기여에 실제 변경 근거 파일이 필요합니다.");
      if (feature.path("commitShas").isEmpty()) throw Problem.invalid("내 기여에 근거 커밋이 필요합니다.");
      for (JsonNode sha : feature.path("commitShas"))
        if (!commits.contains(sha.asText())) throw Problem.invalid("내 기여의 근거 커밋이 수집 기록에 없습니다.");
      for (JsonNode sha : feature.path("commitShas")) {
        boolean matched = false;
        for (JsonNode commit : snapshot.commits())
          if (sha.asText().equals(commit.path("sha").asText()))
            for (JsonNode changed : commit.path("files"))
              for (var source : snapshot.files())
                for (JsonNode evidence : feature.path("evidenceIds"))
                  if (source.id().equals(evidence.asText()) && source.path().equals(changed.path("filename").asText())
                      && !changed.path("patch").asText().isBlank()) matched = true;
        if (!matched) throw Problem.invalid("기여의 각 커밋이 근거 파일의 실제 변경과 연결되어야 합니다: " + sha.asText());
      }
      Set<String> changedPaths = new HashSet<>();
      for (JsonNode sha : feature.path("commitShas"))
        for (JsonNode commit : snapshot.commits())
          if (sha.asText().equals(commit.path("sha").asText()))
            for (JsonNode file : commit.path("files"))
              if (!file.path("patch").asText().isBlank())
                changedPaths.add(file.path("filename").asText());
      boolean linkedChange = false;
      for (JsonNode id : feature.path("evidenceIds"))
        for (var file : snapshot.files())
          if (id.asText().equals(file.id()) && changedPaths.contains(file.path())) linkedChange = true;
      if (!linkedChange)
        throw Problem.invalid("내 기여의 근거 파일이 선택한 커밋의 실제 변경과 연결되지 않습니다.");
    }
    AnalysisGrounding.temporalClaims(payload, snapshot);
    checkEvidence(payload, files);
  }

  private static String normalize(String value) {
    return value.replaceAll("[\\s\\p{Punct}·]", "").toLowerCase(Locale.ROOT);
  }

  private Set<String> uniqueIds(JsonNode nodes) {
    Set<String> result = new HashSet<>();
    for (JsonNode node : nodes)
      if (!node.path("id").asText().matches("[a-zA-Z0-9_-]{1,80}")
          || !result.add(node.path("id").asText()))
        throw Problem.invalid("분석 항목 ID가 유효하지 않거나 중복됐습니다.");
    return result;
  }

  private void checkEvidence(JsonNode node, Set<String> files) {
    if (node.isObject()) {
      if (node.has("evidenceIds"))
        for (JsonNode id : node.path("evidenceIds"))
          if (!files.contains(id.asText())) throw Problem.invalid("분석 근거 파일이 없습니다.");
      node.elements().forEachRemaining(child -> checkEvidence(child, files));
    } else if (node.isArray()) node.forEach(child -> checkEvidence(child, files));
  }
}

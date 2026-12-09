package team.ft.reponote.analysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import java.util.regex.Pattern;
import team.ft.reponote.common.error.Problem;
import team.ft.reponote.github.dto.RepositorySnapshot;
import team.ft.reponote.github.dto.SourceFile;

/** Conservative checks for named Java components; not a complete call-graph parser. */
public final class AnalysisGrounding {
  private AnalysisGrounding() {}

  private static String code(String value) {
    return value.replaceAll("(?s)/\\*.*?\\*/|\"(?:\\\\.|[^\"\\\\])*\"", " ")
        .replaceAll("(?m)//.*$", " ");
  }

  private static SourceFile component(JsonNode node, RepositorySnapshot snapshot) {
    for (JsonNode id : node.path("evidenceIds"))
      for (SourceFile file : snapshot.files())
        if (id.asText().equals(file.id()) && file.path().endsWith("/" + node.path("title").asText() + ".java"))
          return file;
    return null;
  }

  public static void architecture(JsonNode architecture, RepositorySnapshot snapshot) {
    Map<String, JsonNode> nodes = new HashMap<>();
    architecture.path("nodes").forEach(n -> nodes.put(n.path("id").asText(), n));
    List<String> errors = new ArrayList<>();
    for (JsonNode edge : architecture.path("edges")) {
      JsonNode from = nodes.get(edge.path("source").asText()), to = nodes.get(edge.path("target").asText());
      if (from == null || to == null) continue; // ID validation supplies the precise error.
      SourceFile source = component(from, snapshot), target = component(to, snapshot);
      if (source == null || target == null) continue;
      String body = code(source.code()), targetName = to.path("title").asText();
      if (!Pattern.compile("\\b" + Pattern.quote(targetName) + "\\b").matcher(body).find())
        errors.add("코드에 없는 Java 의존 관계입니다: " + from.path("title").asText()
            + " → " + targetName + ". 근거 파일의 실제 의존·호출만 연결하세요.");
      var method = Pattern.compile("([A-Za-z_$][\\w$]*)\\(\\)").matcher(edge.path("label").asText());
      while (method.find())
        if (!Pattern.compile("\\.\\s*" + Pattern.quote(method.group(1)) + "\\s*\\(").matcher(body).find())
          errors.add("출발 파일에 없는 메서드 호출입니다: " + from.path("title").asText()
              + "." + method.group(1) + "(). 실제 호출 이름을 확인하세요.");
    }
    if (!errors.isEmpty()) throw Problem.invalid(String.join(" | ", errors));
  }

  public static List<String> removeUnsupportedEdges(JsonNode part, RepositorySnapshot snapshot) {
    JsonNode graph = part.path("architecture");
    List<String> removed = new ArrayList<>();
    if (!(graph.path("edges") instanceof com.fasterxml.jackson.databind.node.ArrayNode edges)) return removed;
    for (int i = edges.size() - 1; i >= 0; i--) {
      var single = ((com.fasterxml.jackson.databind.node.ObjectNode) graph).deepCopy();
      single.putArray("edges").add(edges.get(i));
      try { architecture(single, snapshot); }
      catch (Problem error) {
        removed.add(error.getMessage());
        AnalysisReviewNotes.add((com.fasterxml.jackson.databind.node.ObjectNode) part, edges.get(i),
            "아키텍처 연결 " + edges.get(i).path("source").asText() + " → " + edges.get(i).path("target").asText(),
            error.getMessage(), "excluded", snapshot);
        edges.remove(i);
      }
    }
    if (!removed.isEmpty())
      ((com.fasterxml.jackson.databind.node.ObjectNode) part).withArray("limitations")
          .add("자동 코드 검사에서 근거를 확인하지 못해 제외한 연결(실행 시 전체 호출 관계를 증명하는 검사는 아님): "
              + String.join(" | ", removed));
    return removed;
  }

  public static List<Map<String, String>> javaTypeReferences(RepositorySnapshot snapshot) {
    List<Map<String, String>> result = new ArrayList<>();
    for (SourceFile source : snapshot.files()) {
      if (!source.path().endsWith(".java")) continue;
      String body = code(source.code());
      for (SourceFile target : snapshot.files()) {
        if (source.id().equals(target.id()) || !target.path().endsWith(".java")) continue;
        String name = target.path().substring(target.path().lastIndexOf('/') + 1).replaceFirst("\\.java$", "");
        if (Pattern.compile("\\b" + Pattern.quote(name) + "\\b").matcher(body).find())
          result.add(Map.of("sourceFileId", source.id(), "targetFileId", target.id(), "targetType", name));
      }
    }
    return result;
  }

  public static List<Map<String, String>> temporalEvidence(RepositorySnapshot snapshot) {
    List<Map<String, String>> facts = new ArrayList<>();
    for (JsonNode commit : snapshot.commits())
      for (JsonNode changed : commit.path("files")) {
        String path = changed.path("filename").asText();
        var current = snapshot.files().stream().filter(file -> file.path().equals(path)).findFirst();
        // Missing from the sample is not proof of deletion from the repository.
        facts.add(Map.of("commitSha", commit.path("sha").asText(),
            "committedAt", commit.path("committedAt").asText(),
            "path", path, "changeAtCommit", changed.path("changeStatus").asText("unknown"),
            "previousPath", changed.path("previousPath").asText(),
            "analysisSha", snapshot.sha(), "stateAtAnalysis", current.isPresent() ? "SOURCE_PRESENT" : "NOT_COLLECTED",
            "currentFileId", current.map(SourceFile::id).orElse("")));
      }
    return facts;
  }

  /** Conflicting historical deletion claims use verifiable facts, not generated present-state prose. */
  public static void clarifyHistoricalDeletions(JsonNode payload, RepositorySnapshot snapshot) {
    // Keep verified temporal conflicts visible even if the model omits that contribution.
    for (Map<String, String> fact : temporalEvidence(snapshot)) {
      if (fact.get("changeAtCommit").equals("removed") && fact.get("stateAtAnalysis").equals("SOURCE_PRESENT"))
        ((com.fasterxml.jackson.databind.node.ObjectNode) payload).withArray("limitations")
            .add("시점 확인 — 커밋 당시: " + fact.get("commitSha") + "에서 " + fact.get("path")
                + " 파일이 삭제되었습니다. 분석 기준: " + snapshot.sha()
                + "에는 같은 경로의 파일 본문이 존재합니다. 현재 삭제 상태를 뜻하지 않으며 복원 시점·담당자·이유는 확인하지 못했습니다.");
    }
    for (JsonNode contribution : payload.path("contributions")) {
      List<String> facts = new ArrayList<>();
      for (Map<String, String> fact : temporalEvidence(snapshot)) {
        if (!fact.get("changeAtCommit").equals("removed") || !fact.get("stateAtAnalysis").equals("SOURCE_PRESENT")) continue;
        boolean cited = false, linked = false;
        for (JsonNode sha : contribution.path("commitShas")) if (sha.asText().equals(fact.get("commitSha"))) cited = true;
        for (JsonNode id : contribution.path("evidenceIds")) if (id.asText().equals(fact.get("currentFileId"))) linked = true;
        if (cited && linked) facts.add("커밋 당시: " + fact.get("commitSha").substring(0, Math.min(7, fact.get("commitSha").length()))
            + "에서 " + fact.get("path") + " 파일이 삭제된 이력이 확인됩니다. 분석 기준: " + snapshot.sha()
            + "에는 같은 경로의 파일 본문이 존재합니다. 이 삭제 이력만으로 현재 기능이 제거됐다고 볼 수 없습니다.");
      }
      if (!facts.isEmpty()) {
        var item = (com.fasterxml.jackson.databind.node.ObjectNode) contribution;
        item.put("title", "과거 파일 삭제 이력과 현재 존재 상태");
        item.put("summary", "인용된 커밋에는 파일 삭제 이력이 있지만 분석 기준 코드에는 해당 파일이 존재합니다. 과거 작업과 현재 상태를 구분해야 합니다.");
        item.put("technical", String.join(" ", facts) + " 복원 시점·담당자·이유와 중간 변경 과정은 이번 근거만으로 확인하지 못했습니다.");
        ((com.fasterxml.jackson.databind.node.ObjectNode)payload).withArray("limitations")
            .add("과거 삭제와 현재 파일 존재가 함께 확인된 기여 항목은 서버가 커밋 변경 종류와 수집된 소스에 근거해 설명을 구성했습니다. 중간 변경 이력은 확인하지 않았습니다.");
      }
    }
  }

  public static void temporalClaims(JsonNode payload, RepositorySnapshot snapshot) {
    for (JsonNode contribution : payload.path("contributions"))
      for (Map<String, String> fact : temporalEvidence(snapshot)) {
        if (!fact.get("changeAtCommit").equals("removed") || !fact.get("stateAtAnalysis").equals("SOURCE_PRESENT")) continue;
        boolean cited = false;
        for (JsonNode sha : contribution.path("commitShas"))
          if (sha.asText().equals(fact.get("commitSha"))) cited = true;
        boolean linked = false;
        for (JsonNode id : contribution.path("evidenceIds"))
          if (id.asText().equals(fact.get("currentFileId"))) linked = true;
        if (!cited || !linked) continue;
        String explanation = contribution.path("technical").asText();
        if (!explanation.contains("커밋 당시") || !explanation.contains("분석 기준"))
          throw Problem.invalid("과거 삭제와 현재 상태를 구분해야 합니다: " + fact.get("path")
              + "는 커밋 " + fact.get("commitSha") + " 당시 removed지만 분석 기준 " + snapshot.sha()
              + "에는 파일 본문이 존재합니다. technical에 '커밋 당시' 변경과 '분석 기준' 현재 존재 상태를 각각 설명하세요. 복원 시점·작성자는 확인되지 않았습니다.");
      }
  }

  public static List<String> uncoveredGroups(JsonNode part, RepositorySnapshot snapshot) {
    Set<String> cited = new HashSet<>();
    for (JsonNode contribution : part.path("contributions"))
      contribution.path("evidenceIds").forEach(id -> cited.add(id.asText()));
    List<String> missing = new ArrayList<>();
    contributionGroups(snapshot).forEach((domain, evidence) -> {
      if (evidence.stream().noneMatch(pair -> cited.contains(pair.get("fileId"))))
        missing.add(domain + " [" + evidence.stream().map(pair -> pair.get("fileId")).distinct()
            .collect(java.util.stream.Collectors.joining(",")) + "]");
    });
    return missing;
  }

  /** Review groups retain commit/file pairs; they are evidence to review, not mandatory claims. */
  public static Map<String, List<Map<String, String>>> contributionGroups(RepositorySnapshot snapshot) {
    Map<String, List<Map<String, String>>> groups = new LinkedHashMap<>();
    for (JsonNode commit : snapshot.commits())
      for (JsonNode changed : commit.path("files"))
        for (SourceFile file : snapshot.files()) {
          if (!file.path().equals(changed.path("filename").asText()) || changed.path("patch").asText().isBlank()) continue;
          String domain = file.path().replaceFirst("/[^/]+$", "")
              .replaceFirst("/(controller|service|repository|entity|dto|client|worker)$", "");
          groups.computeIfAbsent(domain, k -> new ArrayList<>()).add(Map.of(
              "commitSha", commit.path("sha").asText(), "fileId", file.id(), "path", file.path()));
        }
    return groups;
  }
}

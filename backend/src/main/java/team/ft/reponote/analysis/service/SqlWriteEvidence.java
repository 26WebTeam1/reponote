package team.ft.reponote.analysis.service;

import java.util.*;
import java.util.regex.Pattern;
import com.fasterxml.jackson.databind.JsonNode;
import team.ft.reponote.common.error.Problem;
import team.ft.reponote.github.dto.RepositorySnapshot;

/** Extract only simple INSERT values; this is not a SQL parser or proof of runtime execution. */
public final class SqlWriteEvidence {
  private SqlWriteEvidence() {}

  private static final Pattern INSERT = Pattern.compile(
      "(?is)\\bINSERT\\s+INTO\\s+([\\w.]+)\\s*\\(([^()]*)\\)\\s*VALUES\\s*\\(([^()]*)\\)");
  private static final Pattern SIMPLE_VALUE = Pattern.compile(
      "(?i)(?:false|true|null|current_timestamp|[-+]?\\d+(?:\\.\\d+)?|:[A-Za-z_]\\w*|\\?)");

  /** A prose mistake must not discard the other valid items or break concept references. */
  public static void retainSupportedDescriptions(JsonNode payload, RepositorySnapshot snapshot) {
    if (!(payload instanceof com.fasterxml.jackson.databind.node.ObjectNode root)) return;
    for (String key : List.of("contributions", "interviewTips", "codeExplanations", "concepts")) {
      if (!(root.path(key) instanceof com.fasterxml.jackson.databind.node.ArrayNode items)) continue;
      for (int i = items.size() - 1; i >= 0; i--) {
        var item = items.get(i);
        try { validateProfileInitialization(item, snapshot); }
        catch (Problem error) {
          String label = item.path("title").asText(item.path("name").asText("항목"));
          AnalysisReviewNotes.add(root, item, label,
              "설명이 profile_ready 저장값 또는 신규·기존 회원의 처리 구분과 맞지 않습니다.",
              key.equals("concepts") ? "reduced" : "excluded", snapshot);
          if (key.equals("concepts") && item instanceof com.fasterxml.jackson.databind.node.ObjectNode concept) {
            // Keep the name so valid code explanations can still resolve their concept link.
            concept.put("definition", "수집된 INSERT에서 profile_ready에 false를 저장하는 상태 필드입니다.");
            concept.put("application", "이 값은 신규 행 생성에 적용됩니다. 기존 행의 변경 동작은 별도의 UPDATE 대입 목록을 확인해야 합니다.");
            concept.put("question", "INSERT의 초기값과 UPDATE의 변경값은 어떻게 구분하나요?");
            concept.put("answer", "INSERT는 신규 행의 값을 지정합니다. 이 초기값만으로 기존 행도 같은 값으로 변경된다고 판단할 수 없습니다.");
            root.withArray("limitations").add("설명 검토: " + label
                + " 개념 설명은 INSERT 값과 맞지 않아 서버가 확인된 초기값 설명으로 제한했습니다. 원래 생성된 설명은 사용하지 않았습니다.");
          } else {
            items.remove(i);
            root.withArray("limitations").add("설명 제외: " + key + " / " + label
                + " 항목은 profile_ready 저장값 또는 신규·기존 회원 구분과 맞지 않아 제외했습니다. 기능 미구현이라는 뜻은 아니며 나머지 분석은 유지합니다.");
          }
        }
      }
    }
  }

  /** Narrow regression guard for the known profile-ready explanation; not general semantic validation. */
  public static void validateProfileInitialization(JsonNode payload, RepositorySnapshot snapshot) {
    boolean initializesFalse = collect(snapshot).stream().anyMatch(fact ->
        fact.get("scope").equals("analysisSource")
            && "false".equalsIgnoreCase(String.valueOf(((Map<?, ?>) fact.get("insertValues")).get("profile_ready"))));
    boolean hasCompletionUpdate = snapshot.files().stream().anyMatch(file ->
        Pattern.compile("(?is)\\bupdate\\b[^\";]*\\bset\\b[^\";]*\\b(?:profileReady|profile_ready)\\s*=\\s*true\\b")
            .matcher(file.code()).find());
    if (initializesFalse) checkProfileText(payload, hasCompletionUpdate);
  }

  private static void checkProfileText(JsonNode node, boolean hasCompletionUpdate) {
    if (node.isObject()) {
      StringBuilder text = new StringBuilder();
      node.elements().forEachRemaining(value -> { if (value.isTextual()) text.append(value.asText()).append(' '); });
      String description = text.toString();
      if (description.contains("profile_ready") && description.contains("로그인")) {
        boolean completed = description.contains("완료되었음") || description.contains("완전히 입력")
            || description.contains("완료 상태를 DB에 저장");
        boolean unscoped = description.contains("초기화") && !description.contains("신규")
            && !description.contains("최초") && !description.contains("기존");
        boolean allMembers = description.contains("초기화")
            && (description.contains("신규 회원과 기존 회원 모두") || description.contains("모든 회원")
                || description.contains("로그인할 때마다"));
        boolean missingUpdate = hasCompletionUpdate && (description.contains("로직이 포함되어 있지")
            || description.contains("로직이 없") || description.contains("구현되어 있지"));
        if (completed || unscoped || missingUpdate || allMembers)
          throw Problem.invalid("profile_ready 설명이 INSERT 값/적용 대상과 맞지 않습니다. 신규 회원 INSERT에 false(미완료)와 생성 시각을 저장한 변경입니다. "
              + "프로필 완료 기능 추가라고 설명하지 말고, 신규 행 생성과 기존 회원의 ON DUPLICATE KEY UPDATE를 구분하세요. "
              + "관련 title/summary/technical/concepts/interviewTips 모두 확인해 수정하세요. 기존 회원 상태 보존 여부는 UPDATE 대입 목록으로 확인하세요. "
              + (hasCompletionUpdate ? "수집된 소스에 프로필 상태를 true로 변경하는 UPDATE가 있습니다. 완료 처리 미구현이라고 설명하지 마세요." : ""));
      }
    }
    if (node.isContainerNode()) node.elements().forEachRemaining(child -> checkProfileText(child, hasCompletionUpdate));
  }

  public static List<Map<String, Object>> collect(RepositorySnapshot snapshot) {
    List<Map<String, Object>> result = new ArrayList<>();
    for (var file : snapshot.files()) {
      add(result, file.id(), file.path(), "analysisSource", snapshot.sha(), file.code());
      for (var commit : snapshot.commits())
        for (var changed : commit.path("files")) {
          if (!file.path().equals(changed.path("filename").asText())) continue;
          String patch = changed.path("patch").asText();
          add(result, file.id(), file.path(), "commitBefore", commit.path("sha").asText(), lines(patch, '-'));
          add(result, file.id(), file.path(), "commitAfter", commit.path("sha").asText(), lines(patch, '+'));
        }
    }
    return result;
  }

  private static String lines(String patch, char side) {
    return patch.lines().filter(line -> !line.startsWith("---") && !line.startsWith("+++"))
        .filter(line -> line.startsWith("@@") || line.startsWith(" ") || line.startsWith(String.valueOf(side)))
        .map(line -> line.startsWith("@@") ? "[separate diff hunk]" : line.substring(1))
        .collect(java.util.stream.Collectors.joining("\n"));
  }

  private static void add(List<Map<String, Object>> result, String fileId, String path,
      String scope, String sha, String text) {
    var matcher = INSERT.matcher(text);
    while (matcher.find()) {
      String[] columns = matcher.group(2).split(","), values = matcher.group(3).split(",");
      if (columns.length != values.length) continue;
      Map<String, String> assignments = new LinkedHashMap<>();
      boolean simple = true;
      for (int i = 0; i < columns.length; i++) {
        String column = columns[i].trim(), value = values[i].trim();
        if (!column.matches("[A-Za-z_]\\w*") || !SIMPLE_VALUE.matcher(value).matches()) { simple = false; break; }
        assignments.put(column, value);
      }
      if (simple) result.add(Map.of("fileId", fileId, "path", path, "scope", scope, "sha", sha,
          "table", matcher.group(1), "insertValues", assignments));
    }
  }
}

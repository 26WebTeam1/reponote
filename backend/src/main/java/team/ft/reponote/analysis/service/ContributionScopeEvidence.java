package team.ft.reponote.analysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import java.util.regex.Pattern;
import team.ft.reponote.github.dto.RepositorySnapshot;

/** Conservative folder/word checks, not proof that a patch implements every claimed behavior. */
public final class ContributionScopeEvidence {
  private ContributionScopeEvidence() {}
  private static final Pattern FRONT = Pattern.compile("프론트|frontend|front-end|React|화면|버튼|\\bUI\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern BACK = Pattern.compile("백엔드|backend|back-end|Controller|Service|Repository|엔드포인트|데이터베이스|\\bDB\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern CLIENT_CONNECTION = Pattern.compile("프록시|proxy|요청.{0,30}(전달|전송)|응답.{0,20}(수신|표시)", Pattern.CASE_INSENSITIVE);
  private static final Pattern SERVER_IMPLEMENTATION = Pattern.compile("(?:백엔드|서버|엔드포인트|Controller|Service|Repository).{0,30}(?:구현|추가|수정|생성)", Pattern.CASE_INSENSITIVE);

  public static String scope(String path) {
    if (path.startsWith("frontend/")) return "frontend";
    if (path.startsWith("backend/")) return "backend";
    return "unknown";
  }

  public static List<Map<String, String>> pairs(RepositorySnapshot snapshot) {
    List<Map<String, String>> pairs = new ArrayList<>();
    for (var commit : snapshot.commits())
      for (var changed : commit.path("files"))
        for (var file : snapshot.files())
          if (file.path().equals(changed.path("filename").asText()) && !changed.path("patch").asText().isBlank())
            pairs.add(Map.of("commitSha", commit.path("sha").asText(), "fileId", file.id(),
                "path", file.path(), "scope", scope(file.path())));
    return pairs;
  }

  public static void narrowContributions(JsonNode payload, RepositorySnapshot snapshot) {
    if (!(payload instanceof ObjectNode root) || !(root.path("contributions") instanceof ArrayNode items)) return;
    var pairs = pairs(snapshot);
    for (int i = items.size() - 1; i >= 0; i--) {
      if (!(items.get(i) instanceof ObjectNode item)) continue;
      String originalTitle = item.path("title").asText(item.path("id").asText("기여 항목"));
      Set<String> shas = new HashSet<>(), ids = new HashSet<>(), supported = new HashSet<>();
      item.path("commitShas").forEach(v -> shas.add(v.asText()));
      item.path("evidenceIds").forEach(v -> ids.add(v.asText()));
      pairs.stream().filter(p -> shas.contains(p.get("commitSha")) && ids.contains(p.get("fileId")))
          .forEach(p -> supported.add(p.get("scope")));
      List<String> removed = new ArrayList<>();
      for (String field : List.of("title", "summary", "technical")) {
        if (!item.path(field).isTextual()) continue; // Structural validation still handles malformed output.
        List<String> kept = new ArrayList<>();
        for (String sentence : item.path(field).asText().split("(?<=[.!?。])\\s+|\\n+")) {
          boolean front = FRONT.matcher(sentence).find() && !supported.contains("frontend");
          boolean back = BACK.matcher(sentence).find() && !supported.contains("backend");
          // Calling an existing server or configuring a proxy is a frontend change, not a claim to implement that server.
          if (back && supported.contains("frontend") && CLIENT_CONNECTION.matcher(sentence).find()
              && !SERVER_IMPLEMENTATION.matcher(sentence).find()) back = false;
          if (front || back) removed.add(field + ": " + (front ? "프론트" : "백엔드"));
          else kept.add(sentence);
        }
        item.put(field, String.join(" ", kept));
      }
      if (!removed.isEmpty()) {
        String id = item.path("id").asText();
        boolean empty = item.path("title").asText().isBlank() || item.path("summary").asText().isBlank()
            || item.path("technical").asText().isBlank();
        if (empty) items.remove(i);
        AnalysisReviewNotes.add(root, item, originalTitle,
            "인용한 커밋과 파일에서 해당 영역의 변경 근거를 확인하지 못했습니다: " + String.join(", ", removed),
            empty ? "excluded" : "reduced", snapshot);
        root.withArray("limitations").add("기여 범위 확인: " + id + "의 인용 커밋·근거 파일 쌍에서 변경 patch를 확인하지 못한 설명을 "
            + (empty ? "포함한 항목을 제외했습니다" : "문장 단위로 제외했습니다") + " (" + String.join(", ", removed)
            + "). 전체 저장소의 기능 부재를 뜻하지 않습니다. 경로·표현 기반 검사이며 개별 기능 구현까지 증명하지는 않습니다.");
      }
    }
  }
}

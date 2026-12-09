package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.service.SqlWriteEvidence;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.*;
import static org.assertj.core.api.Assertions.*;

class SqlWriteEvidenceTest {
  private final Json json = new Json(new ObjectMapper());
  private RepositorySnapshot snapshot(String code, String patch) {
    var commit = json.object().put("sha", "old");
    commit.putArray("files").addObject().put("filename", "UserRepository.java").put("patch", patch);
    return new RepositorySnapshot("current", List.of(new SourceFile("f", "UserRepository.java", code, "blob")),
        json.read("{}"), List.of(commit), Map.of());
  }

  @Test void distinguishesInsertDefaultsFromUpdatesAndCommitBefore() {
    String before = "INSERT INTO users(login) VALUES(:login)";
    String after = "INSERT INTO users(login,profile_ready,created_at) VALUES(:login,false,CURRENT_TIMESTAMP)";
    var facts = SqlWriteEvidence.collect(snapshot(after
        + " ON DUPLICATE KEY UPDATE login=VALUES(login); UPDATE users SET profile_ready=true", "-" + before + "\n+" + after));
    assertThat(facts).hasSize(3);
    assertThat(facts.get(0)).containsEntry("scope", "analysisSource").containsEntry("sha", "current")
        .containsEntry("insertValues", Map.of("login", ":login", "profile_ready", "false", "created_at", "CURRENT_TIMESTAMP"));
    assertThat(facts.get(1)).containsEntry("scope", "commitBefore").containsEntry("insertValues", Map.of("login", ":login"));
    assertThat(facts.get(2)).containsEntry("scope", "commitAfter").containsEntry("sha", "old");
  }

  @Test void doesNotGuessComplexOrMismatchedValues() {
    for (String sql : List.of("INSERT INTO users(a,b) VALUES(1)",
        "INSERT INTO users(a,b) VALUES(COALESCE(:a,1),false)",
        "INSERT INTO users(a,b) VALUES('x,y',false)"))
      assertThat(SqlWriteEvidence.collect(snapshot(sql, ""))).isEmpty();
  }

  @Test void retainsContextLinesOfMultilinePatch() {
    var facts = SqlWriteEvidence.collect(snapshot("", " INSERT INTO users(login,profile_ready)\n-VALUES(:login,true)\n+VALUES(:login,false)"));
    assertThat(facts).hasSize(2);
    assertThat(facts.get(0)).containsEntry("insertValues", Map.of("login", ":login", "profile_ready", "true"));
    assertThat(facts.get(1)).containsEntry("insertValues", Map.of("login", ":login", "profile_ready", "false"));
  }

  @Test void doesNotJoinSeparateDiffHunksIntoOneStatement() {
    assertThat(SqlWriteEvidence.collect(snapshot("", "@@ -1 +1 @@\n+INSERT INTO users(profile_ready)\n@@ -50 +50 @@\n+VALUES(false)")))
        .isEmpty();
  }

  @Test void rejectsCompletionAndUnscopedLoginInitializationButAcceptsNewMemberScope() {
    var source = snapshot("INSERT INTO users(profile_ready) VALUES(false)", "");
    for (String text : List.of("로그인 시 profile_ready로 완료되었음을 표시합니다.",
        "profile_ready는 로그인 시점에 false로 초기화됩니다.",
        "로그인 시 profile_ready=false로 초기화됩니다. 신규 회원과 기존 회원 모두에 적용됩니다."))
      assertThatThrownBy(() -> SqlWriteEvidence.validateProfileInitialization(json.object().put("description", text), source))
          .hasMessageContaining("신규 회원");
    assertThatCode(() -> SqlWriteEvidence.validateProfileInitialization(json.object().put("description",
        "로그인 시 신규 회원 INSERT에 profile_ready=false를 저장합니다. 기존 회원은 UPDATE 대입 목록을 따릅니다."), source))
        .doesNotThrowAnyException();
    assertThatCode(() -> SqlWriteEvidence.validateProfileInitialization(json.object().put("description",
        "로그인 시 profile_ready로 완료되었음을 표시합니다."), snapshot("", "")))
        .doesNotThrowAnyException();
  }

  @Test void rejectsMissingCompletionLogicWhenAnUpdateIsProvided() {
    var source = snapshot("INSERT INTO users(profile_ready) VALUES(false); update User u set u.profileReady = true where u.id = :id", "");
    assertThatThrownBy(() -> SqlWriteEvidence.validateProfileInitialization(json.object().put("description",
        "로그인 시 신규 회원의 profile_ready=false를 저장합니다. 완료 처리 로직이 포함되어 있지 않습니다."), source))
        .hasMessageContaining("true로 변경하는 UPDATE");
  }

  @Test void keepsValidItemsAndConceptLinksWhenOneDescriptionIsWrong() {
    var source = snapshot("INSERT INTO users(profile_ready) VALUES(false)", "");
    var payload = json.read("""
        {"contributions":[{"id":"good","title":"이미지 삭제","technical":"이미지를 삭제합니다."},
          {"id":"bad","title":"로그인","technical":"profile_ready로 로그인 완료되었음을 표시합니다."}],
         "interviewTips":[{"title":"로그인","description":"profile_ready는 로그인할 때마다 초기화됩니다."}],
         "concepts":[{"name":"profile_ready","definition":"로그인 완료되었음을 표시합니다."}],
         "codeExplanations":[{"fileId":"f","concept":"profile_ready","text":"INSERT 구문입니다."}],
         "limitations":[]}
        """);
    var kept = payload.path("contributions").get(0).deepCopy();
    SqlWriteEvidence.retainSupportedDescriptions(payload, source);
    assertThat(payload.path("contributions").size()).isEqualTo(1);
    assertThat(payload.path("contributions").get(0)).isEqualTo(kept);
    assertThat(payload.path("interviewTips").isEmpty()).isTrue();
    assertThat(payload.path("concepts").get(0).path("name").asText()).isEqualTo("profile_ready");
    assertThat(payload.path("codeExplanations").size()).isEqualTo(1);
    assertThat(payload.path("limitations").size()).isEqualTo(3);
    assertThatCode(() -> SqlWriteEvidence.validateProfileInitialization(payload, source)).doesNotThrowAnyException();
    var once = payload.deepCopy();
    SqlWriteEvidence.retainSupportedDescriptions(payload, source);
    assertThat(payload).isEqualTo(once);
  }
}

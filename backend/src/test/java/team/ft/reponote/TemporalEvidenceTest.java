package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.service.AnalysisGrounding;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.*;
import static org.assertj.core.api.Assertions.*;

class TemporalEvidenceTest {
  private final Json json = new Json(new ObjectMapper());
  private RepositorySnapshot snapshot(boolean collected, String status) {
    var commit = json.object().put("sha","old").put("committedAt","2026-12-01T00:00:00Z");
    var file = commit.putArray("files").addObject().put("filename","src/Handler.java").put("patch","-class Handler {}");
    if (status != null) file.put("changeStatus",status);
    return new RepositorySnapshot("current", collected ? List.of(new SourceFile("f","src/Handler.java","class Handler {}","blob")) : List.of(),
        json.read("{}"),List.of(commit),Map.of());
  }
  @Test void distinguishesHistoricalDeletionFromPresentSource() {
    var fact = AnalysisGrounding.temporalEvidence(snapshot(true,"removed")).get(0);
    assertThat(fact).containsEntry("commitSha","old").containsEntry("analysisSha","current")
        .containsEntry("changeAtCommit","removed").containsEntry("stateAtAnalysis","SOURCE_PRESENT");
  }
  @Test void missingSourceDoesNotMeanDeletedAndLegacyStatusIsUnknown() {
    var fact = AnalysisGrounding.temporalEvidence(snapshot(false,null)).get(0);
    assertThat(fact).containsEntry("stateAtAnalysis","NOT_COLLECTED").containsEntry("changeAtCommit","unknown");
  }
  @Test void rejectsUnqualifiedDeletionButAcceptsSeparateHistoricalAndCurrentDescriptions() {
    var payload=json.read("{\"contributions\":[{\"commitShas\":[\"old\"],\"evidenceIds\":[\"f\"],\"technical\":\"Handler 클래스가 제거되었습니다.\"}]}");
    assertThatThrownBy(() -> AnalysisGrounding.temporalClaims(payload,snapshot(true,"removed")))
        .hasMessageContaining("파일 본문이 존재");
    ((com.fasterxml.jackson.databind.node.ObjectNode)payload.path("contributions").get(0))
        .put("technical","커밋 당시: 파일 삭제. 분석 기준: 같은 경로에 파일이 존재하며 복원 과정은 미확인.");
    assertThatCode(() -> AnalysisGrounding.temporalClaims(payload,snapshot(true,"removed"))).doesNotThrowAnyException();
  }
  @Test void minusLinesInModifiedFileDoNotProveWholeFileDeletion() {
    assertThat(AnalysisGrounding.temporalEvidence(snapshot(true,"modified")).get(0))
        .containsEntry("changeAtCommit","modified");
  }
  @Test void replacesConflictingProseWithBothVerifiedStates() {
    var payload=json.read("{\"contributions\":[{\"commitShas\":[\"old\"],\"evidenceIds\":[\"f\"],\"technical\":\"현재 클래스가 제거되었습니다.\"}],\"limitations\":[]}");
    AnalysisGrounding.clarifyHistoricalDeletions(payload,snapshot(true,"removed"));
    String text=payload.path("contributions").get(0).path("technical").asText();
    assertThat(text).contains("커밋 당시", "분석 기준", "파일 본문이 존재", "확인하지 못했습니다").doesNotContain("현재 클래스가 제거");
    assertThatCode(() -> AnalysisGrounding.temporalClaims(payload,snapshot(true,"removed"))).doesNotThrowAnyException();
    assertThat(payload.path("limitations").size()).isEqualTo(2);
  }

  @Test void disclosesTemporalConflictEvenWhenContributionIsOmitted() {
    var payload=json.read("{\"contributions\":[],\"limitations\":[]}");
    AnalysisGrounding.clarifyHistoricalDeletions(payload,snapshot(true,"removed"));
    assertThat(payload.path("limitations").get(0).asText())
        .contains("커밋 당시", "분석 기준", "현재 삭제 상태를 뜻하지", "확인하지 못했습니다");
    assertThat(payload.path("contributions").size()).isZero();
  }

}

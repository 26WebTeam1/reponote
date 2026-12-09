package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.service.*;
import team.ft.reponote.analysis.model.AnalysisSection;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.dto.*;
import static org.assertj.core.api.Assertions.*;

class AnalysisReviewNotesTest {
  private final Json json=new Json(new ObjectMapper());
  private final RepositorySnapshot snapshot=new RepositorySnapshot("current",
      List.of(new SourceFile("f","backend/A.java","class A {}","blob")),json.read("{}"),
      List.of(json.read("{\"sha\":\"known\"}")),Map.of());
  @Test void preservesKnownCommitAndDeduplicatesWithoutInventingLinks() throws Exception {
    var part=json.object();
    var item=json.read("{\"commitShas\":[\"known\",\"unknown\",\"known\"],\"evidenceIds\":[\"f\"]}");
    AnalysisReviewNotes.add(part,item,"제외 항목","근거 부족","excluded",snapshot);
    AnalysisReviewNotes.add(part,item,"제외 항목","근거 부족","excluded",snapshot);
    assertThat(part.path("reviewItems").size()).isEqualTo(1);
    assertThat(part.path("reviewItems").get(0).path("commitShas")).isEqualTo(json.read("[\"known\"]"));
    var payloads=new AnalysisPayloads(json);
    var first=payloads.empty();first.set("reviewItems",part.path("reviewItems"));
    var merged=payloads.merge(Map.of(AnalysisSection.OVERVIEW,first,AnalysisSection.ARCHITECTURE,first));
    assertThat(merged.path("reviewItems").size()).isEqualTo(1);
    assertThatCode(()->new AnalysisValidator(json).validate(merged,snapshot)).doesNotThrowAnyException();
  }
  @Test void sourceOnlyItemHasNoInferredCommit() {
    var part=json.object();
    AnalysisReviewNotes.add(part,json.read("{\"fileId\":\"f\"}"),"코드 설명","값 불일치","excluded",snapshot);
    assertThat(part.path("reviewItems").get(0).path("commitShas").isEmpty()).isTrue();
  }
}

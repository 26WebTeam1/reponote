package team.ft.reponote.analysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import team.ft.reponote.github.dto.RepositorySnapshot;

/** Server-created review metadata; never infer an author's commit from current source alone. */
public final class AnalysisReviewNotes {
  private AnalysisReviewNotes() {}
  public static void add(ObjectNode payload, JsonNode item, String title, String reason,
      String action, RepositorySnapshot snapshot) {
    Set<String> commits = new HashSet<>(), files = new HashSet<>();
    snapshot.commits().forEach(c -> commits.add(c.path("sha").asText()));
    snapshot.files().forEach(f -> files.add(f.id()));
    var note = payload.objectNode().put("title", title).put("reason", reason).put("action", action);
    var shas = note.putArray("commitShas");
    Set<String> added = new HashSet<>();
    item.path("commitShas").forEach(s -> { if (commits.contains(s.asText()) && added.add(s.asText())) shas.add(s.asText()); });
    var ids = note.putArray("evidenceIds");
    item.path("evidenceIds").forEach(id -> { if (files.contains(id.asText())) ids.add(id.asText()); });
    if (files.contains(item.path("fileId").asText())) ids.add(item.path("fileId").asText());
    var notes = payload.withArray("reviewItems");
    for (var existing : notes) if (existing.equals(note)) return;
    notes.add(note);
  }
}

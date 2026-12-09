package team.ft.reponote.github.service;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import team.ft.reponote.common.error.Problem;
import team.ft.reponote.github.client.GitHubClient;
import team.ft.reponote.github.dto.RepositorySnapshot;
import team.ft.reponote.github.dto.SourceFile;

@Service
public class RepositoryCollector {

  private final GitHubClient github;
  private final int maxFiles, maxChars, maxBytes, maxCommits;

  public RepositoryCollector(
      GitHubClient github,
      @Value("${app.analysis.max-files}") int maxFiles,
      @Value("${app.analysis.max-input-chars}") int maxChars,
      @Value("${app.analysis.max-file-bytes}") int maxBytes,
      @Value("${app.analysis.max-commits}") int maxCommits) {
    this.github = github;
    this.maxFiles = maxFiles;
    this.maxChars = maxChars;
    this.maxBytes = maxBytes;
    this.maxCommits = maxCommits;
  }

  public String resolveSha(long userId, Map<String, Object> project) {
    String root =
        "/repos/"
            + GitHubClient.enc(project.get("owner_login").toString())
            + "/"
            + GitHubClient.enc(project.get("repo_name").toString());
    return github
        .get(userId, root + "/commits/" + GitHubClient.enc(project.get("branch_name").toString()))
        .path("sha")
        .asText();
  }

  public RepositorySnapshot collect(
      long userId, Map<String, Object> project, String sha, Consumer<String> stage) {
    String root =
        "/repos/"
            + GitHubClient.enc(project.get("owner_login").toString())
            + "/"
            + GitHubClient.enc(project.get("repo_name").toString());
    JsonNode tree = github.get(userId, root + "/git/trees/" + sha + "?recursive=1");
    String author = storeLogin(userId);
    // Merge commits repeat other authors' changes; collect original author commits instead.
    List<JsonNode> commits = new ArrayList<>();
    int skippedMerges = 0;
    boolean commitListLimited = false;
    int pageSize = Math.min(Math.max(maxCommits, 1), 100);
    for (int page = 1; page <= 3; page++) {
      JsonNode batch = github.get(userId, root + "/commits?sha=" + sha + "&author="
          + GitHubClient.enc(author) + "&per_page=" + pageSize + "&page=" + page);
      for (JsonNode commit : batch) {
        if (commit.path("parents").size() > 1) { skippedMerges++; continue; }
        if (commits.size() < maxCommits) commits.add(commit);
        else commitListLimited = true;
      }
      if (batch.size() < pageSize) break;
      if (commits.size() >= maxCommits || page == 3) { commitListLimited = true; break; }
    }
    List<JsonNode> details = new ArrayList<>();
    Set<String> changed = new LinkedHashSet<>();
    Set<String> seenPatches = new HashSet<>();
    boolean patchesLimited = false;
    int duplicatePatches = 0;
    int patchBudget = maxChars / 3;
    int patchChars = 0;
    int remainingCommits = commits.size();
    for (JsonNode commit : commits) {
      int commitChars = 0;
      int commitBudget = (patchBudget - patchChars) / Math.max(1, remainingCommits--);
      stage.accept("기여 커밋 수집");
      JsonNode detail = github.get(userId, root + "/commits/" + commit.path("sha").asText());
      var summary = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
      summary.put("sha", detail.path("sha").asText());
      summary.put("committedAt", detail.path("commit").path("committer").path("date").asText());
      summary.put(
          "message",
          detail
              .path("commit")
              .path("message")
              .asText()
              .substring(
                  0, Math.min(1000, detail.path("commit").path("message").asText().length())));
      var changedFiles = summary.putArray("files");
      List<JsonNode> patchFiles = new ArrayList<>();
      for (JsonNode file : detail.path("files"))
        if (eligible(file.path("filename").asText()) && !file.path("patch").asText().isBlank()
            && !seenPatches.contains(file.path("filename").asText() + "\n" + file.path("patch").asText()))
          patchFiles.add(file);
        else if (seenPatches.contains(file.path("filename").asText() + "\n" + file.path("patch").asText()))
          duplicatePatches++;
      int remainingFiles = patchFiles.size();
      for (JsonNode file : patchFiles) {
        String filename = file.path("filename").asText();
        if (!eligible(filename)) continue;
        String rawPatch = file.path("patch").asText();
        if (rawPatch.isBlank()) continue;
        if (seenPatches.contains(filename + "\n" + rawPatch)) { duplicatePatches++; continue; }
        int remaining = Math.min(patchBudget - patchChars, commitBudget - commitChars);
        if (remaining <= 0) { patchesLimited = true; continue; }
        int fileShare = remaining / Math.max(1, remainingFiles--);
        int length = Math.min(rawPatch.length(), Math.min(3000, fileShare));
        if (length == 0) { patchesLimited = true; continue; }
        if (length < rawPatch.length()) patchesLimited = true;
        String patch = redact(rawPatch.substring(0, length));
        seenPatches.add(filename + "\n" + rawPatch);
        changedFiles.addObject().put("filename", filename).put("patch", patch)
            .put("patchTruncated", length < rawPatch.length())
            .put("changeStatus", file.path("status").asText("unknown"))
            .put("previousPath", file.path("previous_filename").asText());
        changed.add(filename);
        // Budget the original text even if masking makes it shorter.
        patchChars += length;
        commitChars += length;
      }
      details.add(summary);
    }
    List<JsonNode> candidates = new ArrayList<>();
    for (JsonNode item : tree.path("tree"))
      if (item.path("type").asText().equals("blob") && eligible(item.path("path").asText()))
        candidates.add(item);
    List<String> changeOrder = new ArrayList<>(changed);
    candidates.sort(Comparator.<JsonNode>comparingInt(n -> priority(n.path("path").asText(), changed))
        .thenComparingInt(n -> changed.contains(n.path("path").asText())
            ? changeOrder.indexOf(n.path("path").asText()) : Integer.MAX_VALUE)
        .thenComparing(n -> n.path("path").asText()));
    // Alternate changed-file directories so one large feature cannot monopolize the file limit.
    Map<String, Deque<JsonNode>> groups = new LinkedHashMap<>();
    List<JsonNode> unchanged = new ArrayList<>();
    for (JsonNode candidate : candidates) {
      String path = candidate.path("path").asText();
      if (!changed.contains(path)) { unchanged.add(candidate); continue; }
      String directory = path.contains("/") ? path.substring(0, path.lastIndexOf('/')) : "";
      directory = directory.replaceFirst("/(controller|service|repository|entity|dto|client|worker|config|error|http|json)$", "");
      groups.computeIfAbsent(directory, key -> new ArrayDeque<>()).add(candidate);
    }
    candidates = new ArrayList<>();
    while (groups.values().stream().anyMatch(group -> !group.isEmpty()))
      for (var group : groups.values()) if (!group.isEmpty()) candidates.add(group.removeFirst());
    // Defer large files rather than letting one file exhaust the source budget.
    // Keep whole files (and original line numbers) for reliable evidence references.
    int sourceShare = Math.max(3000, (maxChars - patchChars) / Math.max(1, maxFiles) * 2);
    List<JsonNode> largeFiles = new ArrayList<>();
    List<JsonNode> balancedFiles = new ArrayList<>();
    for (JsonNode candidate : candidates) {
      if (candidate.path("size").asLong() > sourceShare) largeFiles.add(candidate);
      else balancedFiles.add(candidate);
    }
    for (JsonNode item : unchanged)
      if (!supportFile(item.path("path").asText()) && item.path("size").asLong() <= sourceShare)
        balancedFiles.add(item);
      else largeFiles.add(item);
    balancedFiles.addAll(largeFiles);
    // Stable ordering keeps feature balance while putting runtime evidence before tests/docs.
    balancedFiles.sort(Comparator.comparingInt(n -> supportFile(n.path("path").asText()) ? 1 : 0));
    candidates = balancedFiles;
    // Reserve a runtime entry point for each changed domain before following dependencies.
    Map<String, JsonNode> seeds = new LinkedHashMap<>();
    for (JsonNode item : candidates) {
      String path = item.path("path").asText();
      if (!changed.contains(path) || supportFile(path)) continue;
      if (item.path("size").asLong() > sourceShare && !coreFile(path)) continue;
      String domain = path.substring(0, Math.max(0, path.lastIndexOf('/')))
          .replaceFirst("/(controller|service|repository|entity|dto|client|worker|config|error|http|json)$", "");
      JsonNode previous = seeds.get(domain);
      if (previous == null || (!coreFile(previous.path("path").asText()) && coreFile(path)))
        seeds.put(domain, item);
    }
    Deque<JsonNode> pending = new ArrayDeque<>(seeds.values());
    pending.addAll(candidates);
    Set<String> visited = new HashSet<>();
    Set<String> requiredPaths = new LinkedHashSet<>();
    List<SourceFile> files = new ArrayList<>();
    List<String> omitted = new ArrayList<>();
    int chars = patchChars;
    int seedsRemaining = seeds.size();
    List<JsonNode> seedDependencies = new ArrayList<>();
    while (!pending.isEmpty()) {
      JsonNode item = pending.removeFirst();
      String path = item.path("path").asText();
      if (!visited.add(path)) continue;
      if (seedsRemaining > 0) seedsRemaining--;
      if (files.size() >= maxFiles || item.path("size").asLong() > maxBytes || chars >= maxChars) {
        omitted.add(path);
        continue;
      }
      stage.accept("코드 수집 · " + (files.size() + 1));
      JsonNode blob = github.get(userId, root + "/git/blobs/" + item.path("sha").asText());
      if (!blob.path("encoding").asText().equals("base64")) {
        omitted.add(path);
        continue;
      }
      byte[] bytes = Base64.getMimeDecoder().decode(blob.path("content").asText());
      if (bytes.length > maxBytes) {
        omitted.add(path);
        continue;
      }
      String code = new String(bytes, StandardCharsets.UTF_8);
      if (code.indexOf('\0') >= 0 || chars + code.length() > maxChars) {
        omitted.add(path);
        continue;
      }
      // Preserve line numbers while masking common inline credential assignments.
      code = redact(code);
      files.add(new SourceFile("file-" + files.size(), path, code, item.path("sha").asText()));
      chars += code.length();
      List<JsonNode> dependencies = dependencies(path, code, candidates);
      dependencies.sort(Comparator.comparingInt(n -> coreFile(n.path("path").asText()) ? 0 : 1));
      for (JsonNode dependency : dependencies) requiredPaths.add(dependency.path("path").asText());
      if (seedsRemaining > 0) seedDependencies.addAll(dependencies);
      else {
        seedDependencies.addAll(dependencies);
        for (int i = seedDependencies.size() - 1; i >= 0; i--) {
          JsonNode dependency = seedDependencies.get(i);
          if (coreFile(dependency.path("path").asText())) pending.addFirst(dependency);
          else pending.addLast(dependency);
        }
        seedDependencies.clear();
      }
    }
    if (files.isEmpty()) throw Problem.invalid("분석 가능한 소스 파일이 없습니다.");
    Map<String, Object> coverage = new LinkedHashMap<>();
    coverage.put("treeTruncated", tree.path("truncated").asBoolean());
    coverage.put("eligibleFileCount", candidates.size());
    coverage.put("analysedFileCount", files.size());
    coverage.put("omittedPaths", omitted);
    coverage.put("commitLimit", maxCommits);
    coverage.put("commitListMayBeLimited", commitListLimited);
    coverage.put("collectedCommitCount", commits.size());
    coverage.put("skippedMergeCommits", skippedMerges);
    coverage.put("duplicatePatchesSkipped", duplicatePatches);
    coverage.put("changedSourcePathsOmitted", changed.stream().filter(omitted::contains).toList());
    coverage.put("inputChars", chars);
    coverage.put("requiredSourcePathsOmitted", requiredPaths.stream().filter(omitted::contains).toList());
    coverage.put("commitPatchesLimited", patchesLimited);
    List<String> treePaths = new ArrayList<>();
    int pathChars = 0;
    for (JsonNode entry : tree.path("tree")) {
      String path = entry.path("path").asText();
      if (pathChars + path.length() > 10000) break;
      treePaths.add(path);
      pathChars += path.length();
    }
    coverage.put("treePaths", treePaths);
    coverage.put("pathListLimited", treePaths.size() < tree.path("tree").size());
    coverage.put("note", "파일 목록은 기준 커밋, 언어 비율은 수집 시점의 GitHub 기본 브랜치 통계입니다.");
    return new RepositorySnapshot(
        sha, files, github.get(userId, root + "/languages"), details, coverage);
  }

  private String redact(String value) {
    return value.replaceAll(
        "(?im)^.*(?:password|api[_-]?key|client[_-]?secret|access[_-]?token)\\s*[:=].*$",
        "[credential assignment redacted]");
  }

  private String storeLogin(long userId) {
    return github.get(userId, "/user").path("login").asText();
  }

  private boolean eligible(String path) {
    String p = path.toLowerCase(Locale.ROOT);
    if (p.matches(".*(^|/)(node_modules|vendor|build|dist|target|\\.git)(/|$).*")) return false;
    if (p.matches(".*(^|/)(\\.env[^/]*|[^/]*lock[^/]*|[^/]*\\.(pem|key|p12|pfx))$")) return false;
    return p.matches(
            ".*\\.(java|kt|dart|js|jsx|ts|tsx|html|css|scss|sql|md|gradle|yml|yaml|properties|json|xml|py|go|rs)$")
        || p.endsWith("Dockerfile");
  }

  private boolean coreFile(String path) {
    return path.matches(".*/(controller|service|repository|client|worker)/[^/]+\\.java$");
  }

  // Resolve project-local Java types only; imports of external libraries never trigger downloads.
  private List<JsonNode> dependencies(String path, String code, List<JsonNode> candidates) {
    if (!path.endsWith(".java")) return new ArrayList<>();
    String source = code.replaceAll("(?s)/\\*.*?\\*/|\"(?:\\\\.|[^\"\\\\])*\"", " ")
        .replaceAll("(?m)//.*$", " ");
    var packageMatch = java.util.regex.Pattern.compile("\\bpackage\\s+([\\w.]+)\\s*;").matcher(source);
    String packageName = packageMatch.find() ? packageMatch.group(1) : "";
    List<JsonNode> result = new ArrayList<>();
    for (JsonNode candidate : candidates) {
      String candidatePath = candidate.path("path").asText();
      if (!candidatePath.endsWith(".java") || candidatePath.equals(path) || supportFile(candidatePath)) continue;
      String name = candidatePath.substring(candidatePath.lastIndexOf('/') + 1, candidatePath.length() - 5);
      if (!java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(name) + "\\b").matcher(source).find()) continue;
      String qualified = candidatePath.replace('/', '.').replaceFirst("\\.java$", "");
      boolean samePackage = qualified.endsWith("." + packageName + "." + name);
      var imports = java.util.regex.Pattern.compile("\\bimport\\s+([\\w.]+)(\\*)?\\s*;").matcher(source);
      boolean imported = false;
      while (imports.find()) {
        String importedName = imports.group(1) + (imports.group(2) == null ? "" : name);
        if (qualified.endsWith("." + importedName)) imported = true;
      }
      if (samePackage || imported) result.add(candidate);
    }
    return result;
  }

  private boolean supportFile(String path) {
    return path.matches("(?i).*(^|/)(test|tests|__tests__|docs)(/|$).*")
        || path.matches("(?i).*(Test|Tests|Spec)\\.(java|kt|js|ts)$")
        || path.matches("(?i).*\\.(md|gradle|properties|json|xml)$");
  }

  private int priority(String path, Set<String> changed) {
    if (changed.contains(path)) return 0;
    if (path.matches("(?i).*(readme|package.json|build.gradle|pom.xml|pubspec.yaml)$")) return 1;
    if (path.matches("(?i).*(application|controller|service|repository|router|main|app).*"))
      return 2;
    return 3;
  }
}

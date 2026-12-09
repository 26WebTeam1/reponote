package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;
import team.ft.reponote.common.json.Json;
import team.ft.reponote.github.client.GitHubClient;
import team.ft.reponote.github.service.RepositoryCollector;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.assertj.core.api.Assertions.*;

class RepositoryCollectorTest {
  private final Json json = new Json(new ObjectMapper());
  private final Map<String,Object> project = Map.of("owner_login","me","repo_name","repo");

  private JsonNode commit(String sha, boolean merge) {
    var node=json.object().put("sha",sha);
    node.putArray("parents").addObject().put("sha","parent");
    if(merge) node.withArray("parents").addObject().put("sha","other");
    return node;
  }

  @Test void collectsOriginalCommitsAcrossPagesAndBalancesChangedFeatures() {
    var github=mock(GitHubClient.class);
    String image="src/image/service/ImageService.java", controller="src/image/controller/ImageController.java";
    String registration="src/project/service/RegistrationService.java", analysis="src/analysis/service/Old.java";
    when(github.get(eq(1L),anyString())).thenAnswer(call -> {
      String path=call.getArgument(1);
      if(path.equals("/user")) return json.read("{\"login\":\"me\"}");
      if(path.contains("/git/trees/")) {
        var tree=json.object();
        for(String file:List.of(analysis,controller,image,registration))
          tree.withArray("tree").addObject().put("path",file).put("sha",file).put("type","blob").put("size",10);
        return tree;
      }
      if(path.contains("/commits?")) {
        var result=new ObjectMapper().createArrayNode();
        if(path.endsWith("page=1")) return result.add(commit("merge",true)).add(commit("image",false));
        return result.add(commit("registration",false));
      }
      if(path.contains("/git/blobs/")) return json.object().put("encoding","base64")
          .put("content",Base64.getEncoder().encodeToString("class X {}".getBytes(StandardCharsets.UTF_8)));
      if(path.endsWith("/languages")) return json.read("{}");
      var detail=json.object().put("sha",path.endsWith("/image")?"image":"registration");
      detail.putObject("commit").put("message","feature change");
      if(path.endsWith("/image")) {
        detail.withArray("files").addObject().put("filename",image).put("patch","+deleteProfile()").put("status","modified");
        detail.withArray("files").addObject().put("filename",controller).put("patch","+delete()");
      } else detail.withArray("files").addObject().put("filename",registration).put("patch","+register()");
      return detail;
    });
    var result=new RepositoryCollector(github,2,12000,1000,2).collect(1,project,"head",s->{});
    assertThat(result.commits()).extracting(c->c.path("sha").asText()).containsExactly("image","registration");
    assertThat(result.files()).extracting(f->f.path()).containsExactly(image,registration);
    assertThat(result.coverage().get("skippedMergeCommits")).isEqualTo(1);
    assertThat(result.commits().get(0).path("files").get(0).path("changeStatus").asText()).isEqualTo("modified");
    assertThat(((List<?>)result.coverage().get("changedSourcePathsOmitted")).contains(controller)).isTrue();
    verify(github,never()).get(1,"/repos/me/repo/commits/merge");
  }

  @Test void stopsMergeOnlyHistoryAtThreePages() {
    var github=mock(GitHubClient.class);
    when(github.get(eq(1L),anyString())).thenAnswer(call -> {
      String path=call.getArgument(1);
      if(path.equals("/user")) return json.read("{\"login\":\"me\"}");
      if(path.contains("/commits?")) return new ObjectMapper().createArrayNode().add(commit("merge",true));
      if(path.contains("/git/trees/")) return json.read("{\"tree\":[{\"type\":\"blob\",\"path\":\"App.java\",\"sha\":\"blob\",\"size\":10}]}");
      if(path.contains("/git/blobs/")) return json.read("{\"encoding\":\"base64\",\"content\":\"Y2xhc3MgWCB7fQ==\"}");
      return json.read("{}");
    });
    var result=new RepositoryCollector(github,2,12000,1000,1).collect(1,project,"head",s->{});
    assertThat(result.commits()).isEmpty();
    assertThat(result.coverage().get("commitListMayBeLimited")).isEqualTo(true);
    assertThat(result.coverage().get("skippedMergeCommits")).isEqualTo(3);
    verify(github,never()).get(eq(1L),contains("page=4"));
  }
  @Test void sharesBudgetAcrossFilesAndDeduplicatesRetainedPatches() {
    var github = mock(GitHubClient.class);
    String first = "src/analysis/First.java", skipped = "src/image/Image.java";
    when(github.get(eq(1L), anyString())).thenAnswer(call -> {
      String path = call.getArgument(1);
      if (path.equals("/user")) return json.read("{\"login\":\"me\"}");
      if (path.contains("/git/trees/")) {
        var tree = json.object();
        for (String file : List.of(first, skipped))
          tree.withArray("tree").addObject().put("path", file).put("sha", file).put("type", "blob").put("size", 10);
        return tree;
      }
      if (path.contains("/commits?")) return new ObjectMapper().createArrayNode()
          .add(commit("first", false)).add(commit("second", false)).add(commit("third", false));
      if (path.contains("/git/blobs/")) return json.read("{\"encoding\":\"base64\",\"content\":\"Y2xhc3MgWCB7fQ==\"}");
      if (path.endsWith("/languages")) return json.read("{}");
      var detail = json.object().put("sha", path.substring(path.lastIndexOf('/') + 1));
      detail.putObject("commit").put("message", "change");
      if (path.endsWith("/first"))
        detail.withArray("files").addObject().put("filename", first).put("patch", "+".repeat(4000));
      detail.withArray("files").addObject().put("filename", skipped).put("patch", "+replaceProfile()");
      return detail;
    });
    var result = new RepositoryCollector(github, 2, 18000, 1000, 4).collect(1, project, "head", s -> {});
    assertThat(result.commits().get(0).path("files").size()).isEqualTo(2);
    assertThat(result.commits().get(0).path("files").get(1).path("filename").asText()).isEqualTo(skipped);
    assertThat(result.commits().get(1).path("files").isEmpty()).isTrue();
    assertThat(result.commits().get(2).path("files").isEmpty()).isTrue();
    assertThat(result.coverage().get("duplicatePatchesSkipped")).isEqualTo(2);
    assertThat(result.coverage().get("commitPatchesLimited")).isEqualTo(true);
  }

  @Test void defersLargeFileSoMultipleFeatureSourcesFit() {
    var github = mock(GitHubClient.class);
    List<String> paths = List.of("frontend/Big.jsx", "src/image/Image.java", "src/project/Register.java");
    when(github.get(eq(1L), anyString())).thenAnswer(call -> {
      String path = call.getArgument(1);
      if (path.equals("/user")) return json.read("{\"login\":\"me\"}");
      if (path.contains("/git/trees/")) {
        var tree = json.object();
        for (String file : paths)
          tree.withArray("tree").addObject().put("path", file).put("sha", file).put("type", "blob")
              .put("size", file.endsWith("jsx") ? 8000 : 1000);
        return tree;
      }
      if (path.contains("/commits?")) return new ObjectMapper().createArrayNode().add(commit("change", false));
      if (path.contains("/git/blobs/")) return json.object().put("encoding", "base64")
          .put("content", Base64.getEncoder().encodeToString("x".repeat(path.endsWith("jsx") ? 8000 : 1000).getBytes(StandardCharsets.UTF_8)));
      if (path.endsWith("/languages")) return json.read("{}");
      var detail = json.object().put("sha", "change");
      detail.putObject("commit").put("message", "features");
      for (String file : paths) detail.withArray("files").addObject().put("filename", file).put("patch", "+feature");
      return detail;
    });
    var result = new RepositoryCollector(github, 3, 9000, 10000, 2).collect(1, project, "head", s -> {});
    assertThat(result.files()).extracting(f -> f.path()).containsExactly(paths.get(1), paths.get(2));
    assertThat(result.coverage().get("changedSourcePathsOmitted")).isEqualTo(List.of(paths.get(0)));
  }

  @Test void retainsOlderFeatureEvidenceDespiteLargeRecentTests() {
    var github = mock(GitHubClient.class);
    String registration = "src/project/service/Register.java";
    String test = "src/test/java/LargeTest.java";
    when(github.get(eq(1L), anyString())).thenAnswer(call -> {
      String path = call.getArgument(1);
      if (path.equals("/user")) return json.read("{\"login\":\"me\"}");
      if (path.contains("/git/trees/")) {
        var tree = json.object();
        for (String file : List.of(test, registration))
          tree.withArray("tree").addObject().put("path", file).put("sha", file)
              .put("type", "blob").put("size", file.equals(test) ? 8000 : 1000);
        return tree;
      }
      if (path.contains("/commits?")) {
        var batch = new ObjectMapper().createArrayNode();
        for (int i = 0; i < 10; i++) batch.add(commit("c" + i, false));
        return batch;
      }
      if (path.endsWith("/languages")) return json.read("{}");
      if (path.contains("/git/blobs/")) return json.object().put("encoding", "base64")
          .put("content", Base64.getEncoder().encodeToString("x".repeat(path.endsWith("LargeTest.java") ? 8000 : 1000).getBytes(StandardCharsets.UTF_8)));
      var detail = json.object().put("sha", path.substring(path.lastIndexOf('/') + 1));
      detail.putObject("commit").put("message", "change");
      detail.withArray("files").addObject().put("filename", path.endsWith("c9") ? registration : test)
          .put("patch", path.endsWith("c9") ? "+registerRepository()" : path + "+".repeat(6000));
      return detail;
    });
    var result = new RepositoryCollector(github, 1, 12000, 10000, 10).collect(1, project, "head", stage -> {});
    assertThat(result.commits().get(9).path("files").get(0).path("patch").asText()).isEqualTo("+registerRepository()");
    assertThat(result.files()).extracting(file -> file.path()).containsExactly(registration);
    assertThat((Integer) result.coverage().get("inputChars")).isLessThanOrEqualTo(12000);
  }

  @Test void collectsReferencedServiceAndRepositoryBeforeUnrelatedSmallFiles() {
    var result = collectDependencyFixture(4);
    assertThat(result.files()).extracting(file -> file.path()).containsExactly(
        "src/main/java/app/project/controller/ImportController.java",
        "src/main/java/app/image/controller/ImageController.java",
        "src/main/java/app/project/service/ImportService.java",
        "src/main/java/app/project/repository/ProjectRepository.java");
    assertThat((List<?>) result.coverage().get("requiredSourcePathsOmitted")).isEmpty();
  }

  @Test void reportsReferencedFilesExcludedByFileLimit() {
    var result = collectDependencyFixture(2);
    assertThat((List<String>) result.coverage().get("requiredSourcePathsOmitted"))
        .containsExactly("src/main/java/app/project/service/ImportService.java");
  }

  private team.ft.reponote.github.dto.RepositorySnapshot collectDependencyFixture(int maxFiles) {
    var sources = new LinkedHashMap<String, String>();
    sources.put("src/main/java/app/project/controller/ImportController.java",
        "package app.project.controller; import app.project.service.ImportService; class ImportController { ImportService service; }");
    sources.put("src/main/java/app/image/controller/ImageController.java",
        "package app.image.controller; class ImageController {}");
    sources.put("src/main/java/app/project/dto/Small.java", "package app.project.dto; class Small {}");
    sources.put("src/main/java/app/project/service/ImportService.java",
        "package app.project.service; import app.project.repository.*; class ImportService { ProjectRepository repository; }");
    sources.put("src/main/java/app/project/repository/ProjectRepository.java",
        "package app.project.repository; interface ProjectRepository {}");
    var github = mock(GitHubClient.class);
    when(github.get(eq(1L), anyString())).thenAnswer(call -> {
      String path = call.getArgument(1);
      if (path.equals("/user")) return json.read("{\"login\":\"me\"}");
      if (path.contains("/git/trees/")) {
        var tree = json.object();
        sources.forEach((file, code) -> tree.withArray("tree").addObject().put("path", file)
            .put("sha", file).put("type", "blob").put("size", code.length()));
        return tree;
      }
      if (path.contains("/commits?")) return new ObjectMapper().createArrayNode().add(commit("change", false));
      if (path.contains("/git/blobs/")) return json.object().put("encoding", "base64")
          .put("content", Base64.getEncoder().encodeToString(sources.get(path.substring(path.indexOf("/git/blobs/") + 11)).getBytes(StandardCharsets.UTF_8)));
      if (path.endsWith("/languages")) return json.read("{}");
      var detail = json.object().put("sha", "change");
      detail.putObject("commit").put("message", "controller changes");
      for (String file : sources.keySet().stream().limit(3).toList())
        detail.withArray("files").addObject().put("filename", file).put("patch", "+change");
      return detail;
    });
    return new RepositoryCollector(github, maxFiles, 12000, 10000, 10).collect(1, project, "head", stage -> {});
  }

}

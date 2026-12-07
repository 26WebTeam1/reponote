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
        detail.withArray("files").addObject().put("filename",image).put("patch","+deleteProfile()");
        detail.withArray("files").addObject().put("filename",controller).put("patch","+delete()");
      } else detail.withArray("files").addObject().put("filename",registration).put("patch","+register()");
      return detail;
    });
    var result=new RepositoryCollector(github,2,12000,1000,2).collect(1,project,"head",s->{});
    assertThat(result.commits()).extracting(c->c.path("sha").asText()).containsExactly("image","registration");
    assertThat(result.files()).extracting(f->f.path()).containsExactly(image,registration);
    assertThat(result.coverage().get("skippedMergeCommits")).isEqualTo(1);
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
  @Test void preservesLaterCommitBudgetAndDoesNotDeduplicateSkippedPatches() {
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
    assertThat(result.commits().get(0).path("files").size()).isEqualTo(1);
    assertThat(result.commits().get(1).path("files").get(0).path("filename").asText()).isEqualTo(skipped);
    assertThat(result.commits().get(2).path("files").isEmpty()).isTrue();
    assertThat(result.coverage().get("duplicatePatchesSkipped")).isEqualTo(1);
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

}

package team.ft.reponote;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import team.ft.reponote.analysis.service.AnalysisPayloads;
import team.ft.reponote.common.json.Json;
import com.networknt.schema.*;
import static org.assertj.core.api.Assertions.assertThat;

class AnalysisValidatorTest {
  @Test
  void packagedSchemaValidatesPayloadAndRejectsInvalidShape() throws Exception {
    var json = new Json(new ObjectMapper());
    var payloads = new AnalysisPayloads(json);
    try (var input = getClass().getResourceAsStream("/analysis.schema.json")) {
      var schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
          .getSchema(json.read(new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)));
      assertThat(schema.validate(payloads.empty())).isEmpty();
      assertThat(schema.validate(json.read("{\"schemaVersion\":\"1\"}"))).isNotEmpty();
      var invalid = payloads.empty();
      invalid.putArray("features").addObject().put("id", "missing-fields");
      assertThat(schema.validate(invalid)).isNotEmpty();
    }
  }
}

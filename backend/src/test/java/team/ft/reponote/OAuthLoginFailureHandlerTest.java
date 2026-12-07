package team.ft.reponote;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.*;
import team.ft.reponote.auth.service.OAuthLoginFailureHandler;
import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class OAuthLoginFailureHandlerTest {
  private final OAuthLoginFailureHandler handler =
      new OAuthLoginFailureHandler("https://example.test/");

  @Test
  void reportsMissingSessionWithoutLoggingCodesOrSecrets(CapturedOutput output) throws Exception {
    var request = new MockHttpServletRequest();
    request.setParameter("code", "private-auth-code");
    request.setParameter("state", "private-state");
    var response = new MockHttpServletResponse();
    handler.onAuthenticationFailure(request, response, new OAuth2AuthenticationException(
        new OAuth2Error("authorization_request_not_found"), "private-token-and-secret"));
    assertThat(response.getRedirectedUrl()).isEqualTo(
        "https://example.test/#/setup?error=github&reason=authorization_request_not_found");
    assertThat(output.getOut()).contains("code=authorization_request_not_found", "sessionPresent=false")
        .doesNotContain("private-auth-code", "private-state", "private-token-and-secret");
    assertThat(request.getSession(false)).isNull();
  }

  @Test
  void reportsNestedProviderErrorWithoutLoggingProviderResponse(CapturedOutput output) throws Exception {
    var request = new MockHttpServletRequest();
    request.getSession();
    var response = new MockHttpServletResponse();
    var nested = new OAuth2AuthorizationException(new OAuth2Error("invalid_client", "private-provider-response", null));
    handler.onAuthenticationFailure(request, response, new OAuth2AuthenticationException(
        new OAuth2Error("invalid_token_response"), "private-top-level-message", nested));
    assertThat(response.getRedirectedUrl()).endsWith("reason=invalid_client");
    assertThat(output.getOut()).contains("code=invalid_client", "sessionPresent=true")
        .doesNotContain("private-provider-response", "private-top-level-message");
  }

  @Test
  void unknownProviderErrorIsNotReflectedOrLogged(CapturedOutput output) throws Exception {
    var response = new MockHttpServletResponse();
    handler.onAuthenticationFailure(new MockHttpServletRequest(), response,
        new OAuth2AuthenticationException(new OAuth2Error("untrusted-provider-value")));
    assertThat(response.getRedirectedUrl()).endsWith("reason=oauth_error");
    assertThat(output.getOut()).doesNotContain("untrusted-provider-value");
  }
}

package team.ft.reponote.auth.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class OAuthLoginFailureHandler implements AuthenticationFailureHandler {
  private static final Logger log = LoggerFactory.getLogger(OAuthLoginFailureHandler.class);
  private static final Set<String> CODES = Set.of(
      "authorization_request_not_found", "invalid_state_parameter", "invalid_token_response",
      "invalid_client", "incorrect_client_credentials", "bad_verification_code",
      "redirect_uri_mismatch", "invalid_user_info_response", "access_denied", "invalid_request");
  private final String frontend;

  public OAuthLoginFailureHandler(@Value("${app.frontend-url}") String frontend) {
    this.frontend = frontend.replaceAll("/+$", "");
  }

  @Override
  public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
      AuthenticationException exception) throws IOException {
    String reason = "oauth_error";
    Throwable cause = exception;
    // Only fixed error codes and exception types are recorded. Exception messages may contain
    // provider responses, authorization codes, tokens or secrets and must never be logged here.
    for (int depth = 0; cause != null && depth < 8; depth++, cause = cause.getCause()) {
      String code = cause instanceof OAuth2AuthenticationException auth ? auth.getError().getErrorCode()
          : cause instanceof OAuth2AuthorizationException auth ? auth.getError().getErrorCode() : null;
      if (CODES.contains(code == null ? "" : code)) reason = code;
    }
    log.warn("GitHub OAuth login failed: code={}, sessionPresent={}, exceptionType={}",
        reason, request.getSession(false) != null, exception.getClass().getSimpleName());
    response.sendRedirect(frontend + "/#/setup?error=github&reason=" + reason);
  }
}

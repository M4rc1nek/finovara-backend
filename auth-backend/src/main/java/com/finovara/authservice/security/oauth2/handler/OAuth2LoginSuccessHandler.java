package com.finovara.authservice.security.oauth2.handler;

import com.finovara.authservice.security.oauth2.cookie.OAuth2AuthorizationRequestCookieStore;
import com.finovara.authservice.security.oauth2.cookie.OAuth2PendingLoginCookie;
import com.finovara.authservice.security.oauth2.service.GoogleOAuth2UserService;
import com.finovara.authservice.user.model.User;
import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Set<String> KNOWN_ERROR_CODES = Set.of(
            "email_already_exists",
            "name_already_exists",
            "invalid_input",
            "oauth2_authentication_failed",
            // Generic fallback when an EntityAlreadyExistsException has an unknown message.
            "already_exists"
    );

    private final GoogleOAuth2UserService googleOAuth2UserService;
    private final OAuth2AuthorizationRequestCookieStore authorizationRequestRepository;
    private final OAuth2PendingLoginCookie pendingLoginCookie;

    @Value("${application.frontend-url}")
    private String frontendUrl;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        try {
            if (!(authentication.getPrincipal() instanceof OAuth2User oauth2User)) {
                throw new IllegalStateException("Unsupported principal type");
            }

            User user = googleOAuth2UserService.synchronize(oauth2User);
            pendingLoginCookie.addOAuthPendingLogin(
                    response, user.getId(), UUID.randomUUID().toString(), request.isSecure());

            authorizationRequestRepository.removeAuthorizationRequest(request, response);
            SecurityContextHolder.clearContext();

            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }

            response.sendRedirect(frontendUrl + "/oauth2/verify");

        } catch (EntityAlreadyExistsException | InvalidInputException exception) {
            log.error("OAuth2 business validation failed", exception);
            String errorCode = resolveErrorCode(exception);
            response.sendRedirect(frontendUrl + "/auth?error="
                    + URLEncoder.encode(errorCode, StandardCharsets.UTF_8));

        } catch (RuntimeException exception) {
            log.error("OAuth2 authentication failed", exception);
            response.sendRedirect(frontendUrl + "/auth?error=oauth2_authentication_failed");
        }
    }

    private String resolveErrorCode(RuntimeException exception) {
        String message = exception.getMessage();
        if (message != null && KNOWN_ERROR_CODES.contains(message)) {
            return message;
        }
        return exception instanceof EntityAlreadyExistsException ? "already_exists" : "invalid_input";
    }
}
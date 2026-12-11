package com.finovara.authservice.security.oauth2.handler;

import com.finovara.authservice.security.oauth2.cookie.OAuth2AuthorizationRequestCookieStore;
import com.finovara.authservice.security.oauth2.cookie.OAuth2PendingLoginCookie;
import com.finovara.authservice.security.oauth2.service.GoogleOAuth2UserService;
import com.finovara.authservice.user.model.User;
import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuth2LoginSuccessHandlerTest {

    @Mock
    private GoogleOAuth2UserService googleOAuth2UserService;

    @Mock
    private OAuth2AuthorizationRequestCookieStore authorizationRequestRepository;

    @Mock
    private OAuth2PendingLoginCookie pendingLoginCookie;

    @Mock
    private HttpServletRequest httpServletRequest;

    @Mock
    private HttpServletResponse httpServletResponse;

    @Mock
    private Authentication authentication;

    @Mock
    private HttpSession httpSession;

    @InjectMocks
    private OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;

    private User mockUser;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(oAuth2LoginSuccessHandler, "frontendUrl", "https://localhost:5173");
        mockUser = User.builder()
                .id(1L)
                .username("testuser")
                .email("test@example.com")
                .profileImagePath(null)
                .passwordSet(false)
                .build();
    }

    private void stubSuccessfulFlow(Object principal) {
        when(authentication.getPrincipal()).thenReturn(principal);
        when(googleOAuth2UserService.synchronize(any(OAuth2User.class))).thenReturn(mockUser);
        when(httpServletRequest.getSession(false)).thenReturn(httpSession);
        when(httpServletRequest.isSecure()).thenReturn(true);
    }

    @Nested
    class PrincipalTypeHandling {

        @Test
        void shouldHandleDefaultOidcUserPrincipalWhenAuthenticationSucceeds() throws Exception {
            DefaultOidcUser oidcUser = mock(DefaultOidcUser.class);
            stubSuccessfulFlow(oidcUser);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(googleOAuth2UserService).synchronize(oidcUser);
        }

        @Test
        void shouldHandleGenericOAuth2UserPrincipalWhenAuthenticationSucceeds() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            stubSuccessfulFlow(oauth2User);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(googleOAuth2UserService).synchronize(oauth2User);
        }

        @Test
        void shouldRedirectToErrorWhenPrincipalTypeIsUnsupported() throws Exception {
            when(authentication.getPrincipal()).thenReturn("unsupported-principal");

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).contains("error=oauth2_authentication_failed");
        }

        @Test
        void shouldNotSynchronizeUserWhenPrincipalTypeIsUnsupported() throws Exception {
            when(authentication.getPrincipal()).thenReturn("unsupported-principal");

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verifyNoInteractions(googleOAuth2UserService, pendingLoginCookie);
        }
    }

    @Nested
    class PendingLoginCookieHandling {

        @Test
        void shouldAddPendingLoginCookieWithUserIdWhenAuthenticationSucceeds() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            stubSuccessfulFlow(oauth2User);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(pendingLoginCookie).addOAuthPendingLogin(
                    eq(httpServletResponse), eq(1L), anyString(), eq(true));
        }

        @Test
        void shouldAddPendingLoginCookieWithSecureFlagMatchingRequestWhenRequestIsNotSecure() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            when(googleOAuth2UserService.synchronize(any(OAuth2User.class))).thenReturn(mockUser);
            when(httpServletRequest.getSession(false)).thenReturn(httpSession);
            when(httpServletRequest.isSecure()).thenReturn(false);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(pendingLoginCookie).addOAuthPendingLogin(
                    eq(httpServletResponse), eq(1L), anyString(), eq(false));
        }

        @Test
        void shouldNotAddPendingLoginCookieWhenSynchronizeFails() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            when(googleOAuth2UserService.synchronize(any())).thenThrow(new RuntimeException("unexpected"));

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verifyNoInteractions(pendingLoginCookie);
        }
    }

    @Nested
    class RedirectUrlConstruction {

        @Test
        void shouldRedirectToOAuth2VerifyEndpointWhenAuthenticationSucceeds() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            stubSuccessfulFlow(oauth2User);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(httpServletResponse).sendRedirect("https://localhost:5173/oauth2/verify");
        }
    }

    @Nested
    class CleanupBehaviour {

        @Test
        void shouldInvalidateSessionWhenAuthenticationSucceeds() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            stubSuccessfulFlow(oauth2User);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(httpSession).invalidate();
        }

        @Test
        void shouldNotThrowWhenNoSessionExists() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            stubSuccessfulFlow(oauth2User);
            when(httpServletRequest.getSession(false)).thenReturn(null);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(httpSession, never()).invalidate();
        }

        @Test
        void shouldRemoveAuthorizationRequestCookieWhenAuthenticationSucceeds() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            stubSuccessfulFlow(oauth2User);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(authorizationRequestRepository).removeAuthorizationRequest(httpServletRequest, httpServletResponse);
        }

        @Test
        void shouldClearSecurityContextWhenAuthenticationSucceeds() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            stubSuccessfulFlow(oauth2User);

            SecurityContext spyContext = mock(SecurityContext.class);
            SecurityContextHolder.setContext(spyContext);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

            SecurityContextHolder.clearContext();
        }
    }

    @Nested
    class BusinessExceptionHandling {

        @Test
        void shouldPreserveKnownEmailAlreadyExistsCodeWhenSynchronizationFails() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            EntityAlreadyExistsException ex = new EntityAlreadyExistsException("email_already_exists");
            when(googleOAuth2UserService.synchronize(any())).thenThrow(ex);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).contains("error=email_already_exists");
        }

        @Test
        void shouldPreserveKnownNameAlreadyExistsCodeWhenSynchronizationFails() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            EntityAlreadyExistsException ex = new EntityAlreadyExistsException("name_already_exists");
            when(googleOAuth2UserService.synchronize(any())).thenThrow(ex);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).contains("error=name_already_exists");
        }

        @Test
        void shouldUseSafeDefaultForUnknownEntityAlreadyExistsMessageWhenRedirecting() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            EntityAlreadyExistsException ex = new EntityAlreadyExistsException("untrusted & error=value");
            when(googleOAuth2UserService.synchronize(any())).thenThrow(ex);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).contains("error=already_exists")
                    .doesNotContain("untrusted", "error=value");
        }

        @Test
        void shouldUseInvalidInputDefaultForUnknownInvalidInputMessageWhenRedirecting() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            InvalidInputException ex = new InvalidInputException("Google account is missing required attribute: email");
            when(googleOAuth2UserService.synchronize(any())).thenThrow(ex);

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).contains("error=invalid_input");
        }

        @Test
        void shouldEncodeKnownErrorCodeForRedirectUrlWhenSynchronizationFails() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            when(googleOAuth2UserService.synchronize(any()))
                    .thenThrow(new EntityAlreadyExistsException("email_already_exists"));

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verify(httpServletResponse).sendRedirect("https://localhost:5173/auth?error=email_already_exists");
        }

        @Test
        void shouldRedirectToAuthPageOnBusinessExceptionWhenSynchronizationFails() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            when(googleOAuth2UserService.synchronize(any())).thenThrow(new EntityAlreadyExistsException("err"));

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).startsWith("https://localhost:5173/auth");
        }

        @Test
        void shouldNotRemoveAuthorizationRequestCookieWhenSynchronizeFailsWithBusinessException() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            when(googleOAuth2UserService.synchronize(any())).thenThrow(new EntityAlreadyExistsException("err"));

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            verifyNoInteractions(authorizationRequestRepository);
        }
    }

    @Nested
    class GenericRuntimeExceptionHandling {

        @Test
        void shouldRedirectWithGenericErrorOnRuntimeExceptionWhenSynchronizationFails() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            when(googleOAuth2UserService.synchronize(any())).thenThrow(new RuntimeException("unexpected"));

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).contains("error=oauth2_authentication_failed");
        }

        @Test
        void shouldRedirectToAuthPageOnRuntimeExceptionWhenSynchronizationFails() throws Exception {
            OAuth2User oauth2User = mock(OAuth2User.class);
            when(authentication.getPrincipal()).thenReturn(oauth2User);
            when(googleOAuth2UserService.synchronize(any())).thenThrow(new RuntimeException("unexpected"));

            oAuth2LoginSuccessHandler.onAuthenticationSuccess(httpServletRequest, httpServletResponse, authentication);

            ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
            verify(httpServletResponse).sendRedirect(urlCaptor.capture());
            assertThat(urlCaptor.getValue()).startsWith("https://localhost:5173/auth");
        }
    }
}
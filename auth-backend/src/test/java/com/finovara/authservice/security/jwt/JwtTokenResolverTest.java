package com.finovara.authservice.security.jwt;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class JwtTokenResolverTest {

    private JwtTokenResolver jwtTokenResolver;

    @BeforeEach
    void setUp() {
        jwtTokenResolver = new JwtTokenResolver();
    }

    @Nested
    class AuthorizationHeaderTests {

        @Test
        void shouldResolveBearerTokenWhenAuthorizationHeaderHasBearerPrefix() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Authorization", "Bearer jwt-token");

            Optional<String> token = jwtTokenResolver.resolve(request);

            assertThat(token).contains("jwt-token");
        }

        @Test
        void shouldIgnoreAuthorizationHeaderWithoutBearerPrefixWhenResolvingToken() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Authorization", "jwt-token");

            Optional<String> token = jwtTokenResolver.resolve(request);

            assertThat(token).isEmpty();
        }
    }

    @Nested
    class CookieTests {

        @Test
        void shouldResolveAccessTokenCookieWhenCurrentCookieIsPresent() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setCookies(new Cookie(AccessTokenCookie.COOKIE_NAME, "cookie-token"));

            Optional<String> token = jwtTokenResolver.resolve(request);

            assertThat(token).contains("cookie-token");
        }

        @Test
        void shouldResolveAlternateAccessTokenCookieWhenLegacyCookieIsPresent() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setCookies(new Cookie(AccessTokenCookie.ALTERNATE_COOKIE_NAME, "alternate-cookie-token"));

            Optional<String> token = jwtTokenResolver.resolve(request);

            assertThat(token).contains("alternate-cookie-token");
        }

        @Test
        void shouldPreferCurrentCookieOverLegacyCookieWhenBothArePresent() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setCookies(
                    new Cookie(AccessTokenCookie.ALTERNATE_COOKIE_NAME, "alternate-cookie-token"),
                    new Cookie(AccessTokenCookie.COOKIE_NAME, "current-cookie-token"));

            Optional<String> token = jwtTokenResolver.resolve(request);

            assertThat(token).contains("current-cookie-token");
        }

        @Test
        void shouldFallBackToCookieWhenBearerHeaderIsEmpty() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Authorization", "Bearer ");
            request.setCookies(new Cookie(AccessTokenCookie.COOKIE_NAME, "cookie-token"));

            Optional<String> token = jwtTokenResolver.resolve(request);

            assertThat(token).contains("cookie-token");
        }

        @Test
        void shouldPreferBearerTokenOverCookieWhenBothArePresent() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.addHeader("Authorization", "Bearer bearer-token");
            request.setCookies(new Cookie(AccessTokenCookie.COOKIE_NAME, "cookie-token"));

            Optional<String> token = jwtTokenResolver.resolve(request);

            assertThat(token).contains("bearer-token");
        }
    }
}

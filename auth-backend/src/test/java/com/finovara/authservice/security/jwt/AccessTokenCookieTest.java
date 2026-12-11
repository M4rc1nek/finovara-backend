package com.finovara.authservice.security.jwt;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class AccessTokenCookieTest {

    private MockHttpServletResponse mockHttpServletResponse;

    @BeforeEach
    void setUp() {
        mockHttpServletResponse = new MockHttpServletResponse();
    }

    @Nested
    class AddCookieTests {

        @Test
        void shouldPreserveExistingAccessTokenCookieNameWhenAddingCookie() {
            AccessTokenCookie.add(mockHttpServletResponse, "abc", true);

            Cookie cookie = mockHttpServletResponse.getCookie(AccessTokenCookie.COOKIE_NAME);

            assertThat(cookie).isNotNull();
            assertThat(cookie.getName()).isEqualTo("oauth2_access_token");
        }

        @Test
        void shouldSetPathToRootWhenAddingCookie() {
            AccessTokenCookie.add(mockHttpServletResponse, "token123", true);

            Cookie cookie = mockHttpServletResponse.getCookie(AccessTokenCookie.COOKIE_NAME);

            assertThat(cookie).isNotNull();
            assertThat(cookie.getPath()).isEqualTo("/");
        }

        @Test
        void shouldSetSecureCookieWhenRequestIsSecure() {
            AccessTokenCookie.add(mockHttpServletResponse, "token123", true);

            Cookie cookie = mockHttpServletResponse.getCookie(AccessTokenCookie.COOKIE_NAME);

            assertThat(cookie).isNotNull();
            assertThat(cookie.getSecure()).isTrue();
        }

        @Test
        void shouldSetNonSecureCookieWhenRequestIsNotSecure() {
            AccessTokenCookie.add(mockHttpServletResponse, "token123", false);

            Cookie cookie = mockHttpServletResponse.getCookie(AccessTokenCookie.COOKIE_NAME);

            assertThat(cookie).isNotNull();
            assertThat(cookie.getSecure()).isFalse();
        }

        @Test
        void shouldSetHttpOnlyFlagWhenAddingCookie() {
            AccessTokenCookie.add(mockHttpServletResponse, "token123", true);

            Cookie cookie = mockHttpServletResponse.getCookie(AccessTokenCookie.COOKIE_NAME);

            assertThat(cookie).isNotNull();
            assertThat(cookie.isHttpOnly()).isTrue();
        }

        @Test
        void shouldSetCorrectMaxAgeWhenAddingCookie() {
            AccessTokenCookie.add(mockHttpServletResponse, "token123", true);

            Cookie cookie = mockHttpServletResponse.getCookie(AccessTokenCookie.COOKIE_NAME);

            assertThat(cookie).isNotNull();
            assertThat(cookie.getMaxAge()).isEqualTo(24 * 60 * 60);
        }
    }

    @Nested
    class ClearCookieTests {

        @BeforeEach
        void clearCookie() {
            AccessTokenCookie.clear(mockHttpServletResponse);
        }

        @Test
        void shouldClearCookieValueWhenClearingCookies() {
            Cookie[] cookies = mockHttpServletResponse.getCookies();

            assertThat(cookies).extracting(Cookie::getValue)
                    .containsOnly("");
        }

        @Test
        void shouldClearCurrentAndLegacyCookieNamesWhenClearingCookies() {
            assertThat(mockHttpServletResponse.getHeaders("Set-Cookie")).hasSize(4);
            assertThat(mockHttpServletResponse.getCookies())
                    .extracting(Cookie::getName)
                    .containsExactlyInAnyOrder(
                            AccessTokenCookie.COOKIE_NAME,
                            AccessTokenCookie.COOKIE_NAME,
                            AccessTokenCookie.ALTERNATE_COOKIE_NAME,
                            AccessTokenCookie.ALTERNATE_COOKIE_NAME);
        }

        @Test
        void shouldClearBothSecureAndNonSecureCookiesWhenClearingCookies() {
            Cookie[] cookies = mockHttpServletResponse.getCookies();

            assertThat(cookies).extracting(Cookie::getSecure)
                    .containsExactlyInAnyOrder(true, true, false, false);
        }

        @Test
        void shouldSetMaxAgeToZeroWhenClearing() {
            Cookie[] cookies = mockHttpServletResponse.getCookies();

            assertThat(cookies).extracting(Cookie::getMaxAge)
                    .containsOnly(0);
        }
    }
}
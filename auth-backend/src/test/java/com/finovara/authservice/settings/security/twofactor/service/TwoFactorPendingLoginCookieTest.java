package com.finovara.authservice.settings.security.twofactor.service;

import com.finovara.authservice.settings.security.twofactor.cookie.TwoFactorPendingLoginCookie;
import com.finovara.authservice.settings.security.twofactor.cookie.TokenDelivery;
import com.finovara.authservice.settings.security.twofactor.TwoFactorPendingLogin;
import com.finovara.authservice.settings.security.twofactor.service.code.TwoFactorSecretEncryption;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class TwoFactorPendingLoginCookieTest {

    private static final String ENCRYPTION_SECRET = "test-secret-1234567890";
    private static final String ENCRYPTION_SALT = "5c0744940b5c369b";
    private static final String SOURCE_EVENT_ID = "source:event:id";
    private static final String COOKIE_NAME = "two_factor_pending_login";

    private TwoFactorPendingLoginCookie pendingLoginCookie;
    private TwoFactorSecretEncryption encryption;

    @BeforeEach
    void setUp() {
        encryption = new TwoFactorSecretEncryption();
        ReflectionTestUtils.setField(encryption, "encryptionSecret", ENCRYPTION_SECRET);
        ReflectionTestUtils.setField(encryption, "encryptionSalt", ENCRYPTION_SALT);
        ReflectionTestUtils.invokeMethod(encryption, "initialize");

        pendingLoginCookie = new TwoFactorPendingLoginCookie(encryption);
        ReflectionTestUtils.setField(pendingLoginCookie, "ttlSeconds", 600L);
    }

    @Nested
    class Add {

        @Test
        void shouldEncryptPendingLoginAndPreserveCookieDeliveryModeWhenAdded() {
            MockHttpServletResponse response = new MockHttpServletResponse();
            pendingLoginCookie.add(response, 42L, SOURCE_EVENT_ID, TokenDelivery.COOKIE, true);

            Cookie cookie = response.getCookie(COOKIE_NAME);
            assertThat(cookie).isNotNull();
            assertThat(cookie.getValue()).doesNotContain("42:", SOURCE_EVENT_ID);
            assertThat(cookie.getSecure()).isTrue();
            assertThat(cookie.getMaxAge()).isEqualTo(600);

            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setCookies(cookie);

            assertThat(pendingLoginCookie.read(request))
                    .contains(new TwoFactorPendingLogin(42L, SOURCE_EVENT_ID, TokenDelivery.COOKIE));
        }

        @Test
        void shouldPreserveResponseDeliveryModeWhenAdded() {
            MockHttpServletResponse response = new MockHttpServletResponse();
            pendingLoginCookie.add(response, 42L, SOURCE_EVENT_ID, TokenDelivery.RESPONSE, false);
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setCookies(response.getCookie(COOKIE_NAME));

            assertThat(pendingLoginCookie.read(request))
                    .contains(new TwoFactorPendingLogin(42L, SOURCE_EVENT_ID, TokenDelivery.RESPONSE));
        }
    }

    @Nested
    class Read {

        @Test
        void shouldReturnEmptyWhenCookieIsNotPresent() {
            assertThat(pendingLoginCookie.read(new MockHttpServletRequest())).isEmpty();
        }

        @Test
        void shouldReturnEmptyWhenCookieValueCannotBeDecrypted() {
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setCookies(new Cookie(COOKIE_NAME, "invalid-ciphertext"));

            assertThat(pendingLoginCookie.read(request)).isEmpty();
        }

        @Test
        void shouldReturnEmptyWhenPendingLoginHasExpired() {
            long expiresAt = Instant.now().minusSeconds(1).getEpochSecond();
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setCookies(new Cookie(COOKIE_NAME, encryption.encrypt("42::" + expiresAt + ":COOKIE")));

            assertThat(pendingLoginCookie.read(request)).isEmpty();
        }
    }

    @Nested
    class Clear {

        @Test
        void shouldClearSecureAndNonSecurePendingLoginCookiesWhenClearing() {
            MockHttpServletResponse response = new MockHttpServletResponse();

            pendingLoginCookie.clear(response);

            assertThat(response.getCookies()).hasSize(2)
                    .allSatisfy(cookie -> {
                        assertThat(cookie.getName()).isEqualTo(COOKIE_NAME);
                        assertThat(cookie.getValue()).isEmpty();
                        assertThat(cookie.getMaxAge()).isZero();
                        assertThat(cookie.isHttpOnly()).isTrue();
                    })
                    .extracting(Cookie::getSecure)
                    .containsExactly(false, true);
        }
    }
}

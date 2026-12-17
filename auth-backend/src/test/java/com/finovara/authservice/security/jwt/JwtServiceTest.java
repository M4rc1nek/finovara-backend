package com.finovara.authservice.security.jwt;

import com.finovara.authservice.security.jwt.logout.JwtBlacklistService;
import com.finovara.authservice.user.model.User;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.Key;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    @Mock
    private JwtBlacklistService jwtBlacklistService;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(jwtBlacklistService);
        ReflectionTestUtils.setField(jwtService, "secretKey", base64Secret());
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 60_000L);
    }

    @Nested
    class GenerateToken {

        @Test
        void shouldGenerateTokenForUserWhenUserIsProvided() {
            String token = jwtService.generateToken(user());

            assertEquals(1L, jwtService.extractUserId(token));
        }

        @Test
        void shouldGenerateTokenWithUserIdWhenUserIdAndPasswordStateAreProvided() {
            String token = jwtService.generateToken(2L, false);

            assertEquals(2L, jwtService.extractUserId(token));
        }
    }

    @Nested
    class ExtractUserId {

        @Test
        void shouldExtractNumericUserIdClaimWhenTokenHasNumericClaim() {
            String token = jwtService.generateToken(3L, true);

            assertEquals(3L, jwtService.extractUserId(token));
        }

        @Test
        void shouldExtractUserIdFromStringClaimWhenTokenHasStringClaim() {
            String token = tokenWithSubjectAndClaim("4", "4");

            assertEquals(4L, jwtService.extractUserId(token));
        }

        @Test
        void shouldFallBackToSubjectWhenTokenHasNoUserIdClaim() {
            String token = tokenWithSubjectAndClaim("5", null);

            assertEquals(5L, jwtService.extractUserId(token));
        }
    }

    @Nested
    class IsTokenValid {

        @Test
        void shouldReturnTrueWhenGeneratedTokenIsNotBlacklisted() {
            String token = jwtService.generateToken(user());
            when(jwtBlacklistService.isBlacklisted(token)).thenReturn(false);

            assertTrue(jwtService.isTokenValid(token));
        }

        @Test
        void shouldReturnFalseWhenTokenIsBlacklisted() {
            String token = jwtService.generateToken(user());
            when(jwtBlacklistService.isBlacklisted(token)).thenReturn(true);

            assertFalse(jwtService.isTokenValid(token));
        }

        @Test
        void shouldReturnFalseWhenTokenIsExpired() {
            String token = expiredToken();

            assertFalse(jwtService.isTokenValid(token));
            verifyNoInteractions(jwtBlacklistService);
        }
    }

    @Nested
    class ExtractExpiration {

        @Test
        void shouldReturnExpirationWhenTokenIsValid() {
            String token = jwtService.generateToken(user());

            assertTrue(jwtService.extractExpiration(token).after(new Date()));
        }
    }

    private User user() {
        return User.builder()
                .id(1L)
                .passwordSet(true)
                .build();
    }

    private String base64Secret() {
        byte[] secret = "0123456789ABCDEF0123456789ABCDEF".getBytes(StandardCharsets.UTF_8);
        return Base64.getEncoder().encodeToString(secret);
    }

    private String tokenWithSubjectAndClaim(String subject, String userId) {
        JwtBuilder builder = Jwts.builder().setSubject(subject);
        if (userId != null) {
            builder.claim("userId", userId);
        }
        return builder.signWith(signingKey(), SignatureAlgorithm.HS256).compact();
    }

    private String expiredToken() {
        return Jwts.builder()
                .setSubject("1")
                .claim("userId", 1L)
                .setExpiration(new Date(0))
                .signWith(signingKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    private Key signingKey() {
        return Keys.hmacShaKeyFor(Base64.getDecoder().decode(base64Secret()));
    }
}
package com.finovara.authservice.settings.security.twofactor.service.code;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class AuthenticatorCredentialServiceTest {

    private static final String ENCRYPTION_SALT = "5c0744940b5c369b";

    private AuthenticatorCredentialService credentialService;

    @BeforeEach
    void setUp() {
        credentialService = new AuthenticatorCredentialService(createSecretEncryption(), new BCryptPasswordEncoder());
    }

    private static TwoFactorSecretEncryption createSecretEncryption() {
        TwoFactorSecretEncryption encryption = new TwoFactorSecretEncryption();
        ReflectionTestUtils.setField(encryption, "encryptionSecret", "unit-test-encryption-secret");
        ReflectionTestUtils.setField(encryption, "encryptionSalt", ENCRYPTION_SALT);
        ReflectionTestUtils.invokeMethod(encryption, "initialize");
        return encryption;
    }

    @Nested
    class FindAuthenticatorCodeTimeStep {
        @Test
        void shouldFindAuthenticatorCodeTimeStepWhenCodeIsValid() throws Exception {
            String secret = credentialService.generateAuthenticatorSecret();
            long timestamp = System.currentTimeMillis() / 1000;
            long timeStep = timestamp / 30;
            String code = new DefaultCodeGenerator().generate(secret, timeStep);

            assertThat(credentialService.findCodeTimeStep(secret, code, timestamp)).isEqualTo(timeStep);
            assertThat(credentialService.findCodeTimeStep(secret, "invalid", timestamp)).isNull();
        }
    }

    @Nested
    class EncryptAndDecryptSecret {
        @Test
        void shouldEncryptAndDecryptSecretsUsingDifferentNoncesWhenEncryptingAuthenticatorSecret() {
            String secret = credentialService.generateAuthenticatorSecret();

            String firstCiphertext = credentialService.encryptAuthenticatorSecret(secret);
            String secondCiphertext = credentialService.encryptAuthenticatorSecret(secret);

            assertThat(firstCiphertext).isNotEqualTo(secondCiphertext);
            assertThat(credentialService.decryptAuthenticatorSecret(firstCiphertext)).isEqualTo(secret);
            assertThat(credentialService.decryptAuthenticatorSecret(secondCiphertext)).isEqualTo(secret);
        }
    }

    @Nested
    class GenerateRecoveryCodes {
        @Test
        void shouldGenerateUniqueHighEntropyBackupCodesAndNormalizeFormattingWhenGeneratingRecoveryCodes() {
            List<String> codes = credentialService.generateRecoveryCodes();

            assertThat(codes).hasSize(10).doesNotHaveDuplicates();
            assertThat(codes).allSatisfy(code -> assertThat(code).hasSize(19));
            String hash = credentialService.hashRecoveryCode(codes.getFirst());
            assertThat(credentialService.matchesRecoveryCode(" " + codes.getFirst().toUpperCase(), hash)).isTrue();
            assertThat(credentialService.matchesRecoveryCode(codes.get(1), hash)).isFalse();
        }
    }
}

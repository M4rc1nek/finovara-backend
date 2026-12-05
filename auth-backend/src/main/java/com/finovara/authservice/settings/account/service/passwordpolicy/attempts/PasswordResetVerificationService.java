package com.finovara.authservice.settings.account.service.passwordpolicy.attempts;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.repository.AccountSettingsRepository;
import com.finovara.authservice.util.attempts.properties.VerificationCodeProperties;
import com.finovara.authservice.util.attempts.dto.AttemptsContext;
import com.finovara.authservice.util.attempts.VerificationCodeAttemptsTemplate;
import com.finovara.authservice.util.attempts.VerificationCodeVerifier;
import com.finovara.authservice.util.authorization.generator.SecretGenerator;
import com.finovara.authservice.util.attempts.dto.VerificationCodeData;
import com.finovara.authservice.util.settings.account.AccountSettingsManager;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PasswordResetVerificationService {

    private static final String ATTEMPTS_EXCEEDED_MESSAGE = "Password reset attempts limit exceeded";

    private final SecretGenerator secretGenerator;
    private final VerificationCodeVerifier verificationCodeVerifier;
    private final VerificationCodeAttemptsTemplate attemptsTemplate;
    private final AccountSettingsRepository accountSettingsRepository;
    private final AccountSettingsManager accountSettingsManager;
    private final VerificationCodeProperties properties;
    private final PasswordResetCodeWriter codeWriter;

    public int generateCode() {
        return secretGenerator.generateSecureCode();
    }

    public void saveCode(Long userId, int code) {
        codeWriter.saveCode(userId, code, LocalDateTime.now().plusMinutes(properties.getCodeExpirationMinutes()));
    }

    public VerificationCodeData verifyCodeOrThrow(String email, Integer providedCode) {
        AttemptsContext context = new AttemptsContext(properties.getMaxAttempts(), properties.getAttemptsExpirationMinutes(), ATTEMPTS_EXCEEDED_MESSAGE);
        var codeData = accountSettingsRepository.findPasswordResetCodeByUserEmail(email)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Account settings not found"));

        verificationCodeVerifier.verifyAttemptsOrThrow(codeData.code(), codeData.expiresAt(),
                providedCode, context, new PasswordResetAttemptsHandler(email, accountSettingsManager));
        return codeData;
    }

    public AttemptsDto getCurrentAttempts(String email) {
        AttemptsContext context = new AttemptsContext(properties.getMaxAttempts(), properties.getAttemptsExpirationMinutes(), ATTEMPTS_EXCEEDED_MESSAGE);
        return attemptsTemplate.getCurrent(context, accountSettingsRepository.getPasswordResetAttemptsByUserEmail(email));
    }

    public void removeCode(AccountSettings settings) {
        settings.setResetPasswordCode(null);
        settings.setResetPasswordCodeExpiresAt(null);
        settings.setPasswordResetAttempts(0);
        accountSettingsRepository.save(settings);
    }
}
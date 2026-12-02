package com.finovara.authservice.settings.account.service.emailpolicy.attempts;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.dto.EmailChangeCodeData;
import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.repository.AccountSettingsRepository;
import com.finovara.authservice.util.attempts.properties.VerificationCodeProperties;
import com.finovara.authservice.util.attempts.dto.AttemptsContext;
import com.finovara.authservice.util.attempts.VerificationCodeAttemptsTemplate;
import com.finovara.authservice.util.attempts.VerificationCodeVerifier;
import com.finovara.authservice.util.authorization.generator.SecretGenerator;
import com.finovara.authservice.util.settings.account.AccountSettingsManager;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class EmailChangeVerificationService {

    private static final String ATTEMPTS_EXCEEDED_MESSAGE = "Email change attempts limit exceeded";

    private final SecretGenerator secretGenerator;
    private final VerificationCodeVerifier verificationCodeVerifier;
    private final VerificationCodeAttemptsTemplate attemptsTemplate;
    private final AccountSettingsRepository accountSettingsRepository;
    private final AccountSettingsManager accountSettingsManager;
    private final VerificationCodeProperties properties;

    @Transactional
    public int generateCode(AccountSettings settings, String pendingEmail) {
        int code = secretGenerator.generateSecureCode();
        settings.setEmailChangeCode(code);
        settings.setEmailChangeCodeExpiresAt(LocalDateTime.now().plusMinutes(properties.getCodeExpirationMinutes()));
        settings.setPendingEmail(pendingEmail);
        accountSettingsRepository.save(settings);
        return code;
    }

    public EmailChangeCodeData verifyCodeOrThrow(Long userId, Integer providedCode) {
        AttemptsContext context = new AttemptsContext(properties.getMaxAttempts(), properties.getAttemptsExpirationMinutes(), ATTEMPTS_EXCEEDED_MESSAGE);
        EmailChangeCodeData codeData = accountSettingsRepository.findEmailChangeCodeByUserId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Account settings not found"));

        verificationCodeVerifier.verifyAttemptsOrThrow(codeData.code(), codeData.expiresAt(),
                providedCode, context, new EmailChangeAttemptsHandler(userId, accountSettingsManager));
        return codeData;
    }

    public AttemptsDto getCurrentAttempts(Long userId) {
        AttemptsContext context = new AttemptsContext(properties.getMaxAttempts(), properties.getAttemptsExpirationMinutes(), ATTEMPTS_EXCEEDED_MESSAGE);
        return attemptsTemplate.getCurrent(context, accountSettingsRepository.getEmailChangeAttemptsByUserId(userId));
    }

    @Transactional
    public void removeCode(AccountSettings settings) {
        settings.setEmailChangeCode(null);
        settings.setEmailChangeCodeExpiresAt(null);
        settings.setPendingEmail(null);
        settings.setEmailChangeAttempts(0);
        accountSettingsRepository.save(settings);
    }
}
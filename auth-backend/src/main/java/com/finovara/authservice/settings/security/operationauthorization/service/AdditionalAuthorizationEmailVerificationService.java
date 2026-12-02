package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.account.service.verification.VerificationCodeEmailSender;
import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeData;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeRequest;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeResponse;
import com.finovara.authservice.settings.security.operationauthorization.service.attempts.AdditionalAuthorizationAttemptsHandler;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.attempts.VerificationCodeAttemptsTemplate;
import com.finovara.authservice.util.attempts.VerificationCodeVerifier;
import com.finovara.authservice.util.attempts.dto.AttemptsContext;
import com.finovara.authservice.util.attempts.properties.VerificationCodeProperties;
import com.finovara.authservice.util.authorization.generator.SecretGenerator;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AdditionalAuthorizationEmailVerificationService {

    private static final String ATTEMPTS_EXCEEDED_MESSAGE = "Additional authorization code attempts limit exceeded";

    private final VerificationCodeEmailSender verificationCodeEmailSender;
    private final SecretGenerator secretGenerator;
    private final VerificationCodeVerifier verificationCodeVerifier;
    private final VerificationCodeAttemptsTemplate attemptsTemplate;
    private final SecuritySettingsRepository securitySettingsRepository;
    private final VerificationCodeProperties properties;
    private final UserManagerService userManagerService;
    private final SecuritySettingsManager securitySettingsManager;
    private final AdditionalAuthorizationEmailVerificationWriter writer;

    @Transactional
    public void requestAdditionalAuthorizationEmail(Long userId) {
        User user = userManagerService.getUserByIdOrThrow(userId);
        SecuritySettings settings = user.getSecuritySettings();

        int code = secretGenerator.generateSecureCode();
        settings.setAdditionalAuthorizationEmailCode(code);
        settings.setAdditionalAuthorizationEmailCodeExpiresAt(LocalDateTime.now().plusMinutes(properties.getCodeExpirationMinutes()));
        securitySettingsRepository.save(settings);

        verificationCodeEmailSender.sendAuthorizationConfirmCode(user, user.getEmail(), code);
    }

    public AdditionalAuthorizationEmailCodeResponse enableAdditionalAuthorizationByEmailCode(Long userId, AdditionalAuthorizationEmailCodeRequest dto, HttpServletRequest httpServletRequest) {
        AttemptsContext context = new AttemptsContext(properties.getMaxAttempts(), properties.getAttemptsExpirationMinutes(), ATTEMPTS_EXCEEDED_MESSAGE);
        AdditionalAuthorizationEmailCodeData codeData = securitySettingsRepository.findAdditionalAuthorizationEmailCodeByUserId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Security settings not found"));

        verificationCodeVerifier.verifyAttemptsOrThrow(codeData.code(), codeData.expiresAt(), dto.code(), context, new AdditionalAuthorizationAttemptsHandler(userId, securitySettingsManager));

        AttemptsDto attemptsDto = attemptsTemplate.getCurrent(context, securitySettingsRepository.getAdditionalAuthorizationAttemptsByUserId(userId));

        return writer.enableAdditionalAuthorization(userId, codeData.code(), attemptsDto, httpServletRequest);
    }
}

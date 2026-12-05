package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.exception.badrequest.VerificationCodeAlreadyUsedException;
import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeResponse;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.authorization.dto.ConfirmAuthorizationCodeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AdditionalAuthorizationEmailVerificationWriter {

    private final SecuritySettingsRepository securitySettingsRepository;
    private final SecuritySettingsManager securitySettingsManager;
    private final UserManagerService userManagerService;
    private final OutboxService outboxService;

    @Transactional
    public AdditionalAuthorizationEmailCodeResponse enableAdditionalAuthorization(Long userId, Integer verifiedCode,
                                                                                   AttemptsDto attemptsDto, String generatedCode,
                                                                                   String encodedCode, AccountChangeActivityEvent activity) {
        userManagerService.getUserByIdForUpdateOrThrow(userId);
        SecuritySettings securitySettings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);

        if (verifiedCode == null || !Objects.equals(securitySettings.getAdditionalAuthorizationEmailCode(), verifiedCode)) {
            throw new VerificationCodeAlreadyUsedException("Verification code has already been used");
        }

        securitySettings.setAdditionalAuthorizationCode(encodedCode);
        securitySettings.setAdditionalAuthorizationEnabled(true);

        securitySettings.setAdditionalAuthorizationEmailCode(null);
        securitySettings.setAdditionalAuthorizationEmailCodeExpiresAt(null);
        securitySettings.setAdditionalAuthorizationAttempts(0);
        securitySettingsRepository.save(securitySettings);

        outboxService.save("User", userId.toString(), "account.changed", activity);

        return new AdditionalAuthorizationEmailCodeResponse(new ConfirmAuthorizationCodeDto(generatedCode), attemptsDto);
    }
}

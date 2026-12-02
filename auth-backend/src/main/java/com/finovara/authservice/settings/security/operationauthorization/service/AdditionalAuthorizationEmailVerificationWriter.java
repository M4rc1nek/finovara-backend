package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.exception.badrequest.VerificationCodeAlreadyUsedException;
import com.finovara.authservice.settings.account.dto.AttemptsDto;
import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationEmailCodeResponse;
import com.finovara.authservice.util.authorization.generator.SecretGenerator;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.authorization.dto.ConfirmAuthorizationCodeDto;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class AdditionalAuthorizationEmailVerificationWriter {

    private final SecretGenerator secretGenerator;
    private final SecuritySettingsRepository securitySettingsRepository;
    private final SecuritySettingsManager securitySettingsManager;
    private final UserManagerService userManagerService;
    private final PasswordEncoder passwordEncoder;
    private final OutboxService outboxService;

    @Transactional
    public AdditionalAuthorizationEmailCodeResponse enableAdditionalAuthorization(Long userId, Integer verifiedCode, AttemptsDto attemptsDto, HttpServletRequest httpServletRequest) {
        userManagerService.getUserByIdForUpdateOrThrow(userId);
        SecuritySettings securitySettings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);

        if (verifiedCode == null || !Objects.equals(securitySettings.getAdditionalAuthorizationEmailCode(), verifiedCode)) {
            throw new VerificationCodeAlreadyUsedException("Verification code has already been used");
        }

        String generatedCode = secretGenerator.generateAdditionalAuthorizationCode();
        securitySettings.setAdditionalAuthorizationCode(passwordEncoder.encode(generatedCode));
        securitySettings.setAdditionalAuthorizationEnabled(true);

        securitySettings.setAdditionalAuthorizationEmailCode(null);
        securitySettings.setAdditionalAuthorizationEmailCodeExpiresAt(null);
        securitySettings.setAdditionalAuthorizationAttempts(0);
        securitySettingsRepository.save(securitySettings);

        String ipAddress = getClientIpAddress(httpServletRequest);
        outboxService.save("User", userId.toString(), "account.changed",
                new AccountChangeActivityEvent(userId, AccountChangeActivityType.ADDITIONAL_AUTHORIZATION_ENABLED,
                        getBrowser(httpServletRequest), ipAddress, getLocationFromIp(ipAddress), LocalDateTime.now()));

        return new AdditionalAuthorizationEmailCodeResponse(new ConfirmAuthorizationCodeDto(generatedCode), attemptsDto);
    }
}

package com.finovara.authservice.settings.security.twofactor.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorSettingsData;
import com.finovara.authservice.settings.security.twofactor.service.code.AuthenticatorCredentialService;
import com.finovara.authservice.settings.security.twofactor.service.code.TwoFactorCodeVerificationService;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TwoFactorLoginChallengeOperations {

    private final UserRepository userRepository;
    private final AuthenticatorCredentialService authenticatorCredentialService;
    private final TwoFactorCodeVerificationService codeVerificationService;
    private final TwoFactorSettingsWriter writer;

    public boolean verifyLoginChallengeCode(Long userId, String code) {
        TwoFactorSettingsData data = userRepository.findTwoFactorSettingsByUserId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
        SecuritySettings settings = data.toSettings();
        if (!settings.isTwoFactorEnabled() || codeVerificationService.isLocked(settings)) {
            if (settings.getTwoFactorFailedAttempts() != data.failedAttempts()
                    || !Objects.equals(settings.getTwoFactorLockedUntil(), data.lockedUntil())) {
                writer.updateStateIfUnchanged(userId, data, settings, null);
            }
            return false;
        }

        String secret = authenticatorCredentialService.decryptAuthenticatorSecret(settings.getTwoFactorSecret());
        boolean verified = codeVerificationService.verifyAuthenticatorCode(settings, secret, code)
                || codeVerificationService.verifyAndConsumeRecoveryCode(settings, code);
        return writer.updateStateIfUnchanged(userId, data, settings, null) && verified;
    }
}

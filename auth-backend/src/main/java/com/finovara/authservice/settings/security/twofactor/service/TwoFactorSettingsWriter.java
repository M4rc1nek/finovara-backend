package com.finovara.authservice.settings.security.twofactor.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorSettingsData;
import com.finovara.authservice.settings.security.twofactor.service.code.TwoFactorCodeVerificationService;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TwoFactorSettingsWriter {

    private final SecuritySettingsManager securitySettingsManager;
    private final SecuritySettingsRepository securitySettingsRepository;
    private final UserRepository userRepository;
    private final TwoFactorCodeVerificationService codeVerificationService;
    private final OutboxService outboxService;

    @Transactional
    public void startAuthenticatorSetup(Long userId, String encryptedSecret, LocalDateTime expiresAt) {
        lockUser(userId);
        SecuritySettings settings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);
        if (settings.isTwoFactorEnabled()) {
            throw new EntityAlreadyExistsException("Two-factor authentication is already enabled");
        }
        settings.setTwoFactorPendingSecret(encryptedSecret);
        settings.setTwoFactorPendingExpiresAt(expiresAt);
        securitySettingsRepository.save(settings);
    }

    @Transactional
    public boolean clearPendingSetupIfUnchanged(Long userId, TwoFactorSettingsData expected) {
        lockUser(userId);
        SecuritySettings settings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);
        if (settings.isTwoFactorEnabled() != expected.enabled()
                || !Objects.equals(settings.getTwoFactorPendingSecret(), expected.pendingSecret())
                || !Objects.equals(settings.getTwoFactorPendingExpiresAt(), expected.pendingExpiresAt())) {
            return false;
        }
        settings.setTwoFactorPendingSecret(null);
        settings.setTwoFactorPendingExpiresAt(null);
        securitySettingsRepository.save(settings);
        return true;
    }

    @Transactional
    public boolean registerFailedAttemptIfUnchanged(Long userId, TwoFactorSettingsData expected) {
        lockUser(userId);
        SecuritySettings settings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);
        if (settings.isTwoFactorEnabled() != expected.enabled()
                || !Objects.equals(settings.getTwoFactorSecret(), expected.secret())
                || !Objects.equals(settings.getTwoFactorPendingSecret(), expected.pendingSecret())) {
            return false;
        }
        codeVerificationService.registerFailedAttempt(settings);
        securitySettingsRepository.save(settings);
        return true;
    }

    @Transactional
    public boolean updateStateIfUnchanged(Long userId, TwoFactorSettingsData expected,
                                          SecuritySettings evaluated, AccountChangeActivityEvent activity) {
        lockUser(userId);
        SecuritySettings settings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);
        if (!hasSameTwoFactorState(settings, expected)) {
            if (evaluated.getTwoFactorFailedAttempts() > expected.failedAttempts()
                    && hasSameVerificationConfiguration(settings, expected)) {
                codeVerificationService.registerFailedAttempt(settings);
                securitySettingsRepository.save(settings);
            }
            return false;
        }

        settings.applyTwoFactorState(evaluated);
        securitySettingsRepository.save(settings);

        if (activity != null) {
            outboxService.save("User", userId.toString(), "account.changed", activity);
        }
        return true;
    }

    private boolean hasSameTwoFactorState(SecuritySettings current, TwoFactorSettingsData expected) {
        return hasSameVerificationConfiguration(current, expected)
                && Objects.equals(current.getTwoFactorPendingExpiresAt(), expected.pendingExpiresAt())
                && Objects.equals(current.getTwoFactorBackupCodes(), expected.backupCodes())
                && current.getTwoFactorFailedAttempts() == expected.failedAttempts()
                && Objects.equals(current.getTwoFactorLockedUntil(), expected.lockedUntil())
                && Objects.equals(current.getTwoFactorLastUsedStep(), expected.lastUsedStep());
    }

    private boolean hasSameVerificationConfiguration(SecuritySettings current, TwoFactorSettingsData expected) {
        return current.isTwoFactorEnabled() == expected.enabled()
                && Objects.equals(current.getTwoFactorSecret(), expected.secret())
                && Objects.equals(current.getTwoFactorPendingSecret(), expected.pendingSecret());
    }

    private void lockUser(Long userId) {
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }
}

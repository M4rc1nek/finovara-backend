package com.finovara.authservice.settings.security.twofactor.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.twofactor.dto.AuthenticatorSetupResponse;
import com.finovara.authservice.settings.security.twofactor.dto.RecoveryCodesResponse;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorSettingsData;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusDto;
import com.finovara.authservice.settings.security.twofactor.dto.TwoFactorStatusResponse;
import com.finovara.authservice.settings.security.twofactor.service.code.AuthenticatorCredentialService;
import com.finovara.authservice.settings.security.twofactor.service.code.TwoFactorCodeVerificationService;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.authservice.exception.unauthorized.InvalidCredentialsException;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class TwoFactorSettingsOperations {

    private final UserRepository userRepository;
    private final AuthenticatorCredentialService authenticatorCredentialService;
    private final TwoFactorCodeVerificationService codeVerificationService;
    private final TwoFactorSettingsWriter writer;

    public TwoFactorStatusResponse getTwoFactorStatus(Long userId) {
        TwoFactorStatusDto status = userRepository.findTwoFactorStatusByUserId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
        return new TwoFactorStatusResponse(status.twoFactorEnabled(),
                codeVerificationService.getRemainingRecoveryCodeCount(status.twoFactorBackupCodes()));
    }

    public AuthenticatorSetupResponse startAuthenticatorSetup(Long userId) {
        TwoFactorSettingsData data = loadSettings(userId);
        if (data.enabled()) {
            throw new EntityAlreadyExistsException("Two-factor authentication is already enabled");
        }

        String secret = authenticatorCredentialService.generateAuthenticatorSecret();
        String encryptedSecret = authenticatorCredentialService.encryptAuthenticatorSecret(secret);
        String setupUri = authenticatorCredentialService.createAuthenticatorSetupUri(secret, data.email());
        writer.startAuthenticatorSetup(userId, encryptedSecret, LocalDateTime.now().plusMinutes(10));
        return new AuthenticatorSetupResponse(secret, setupUri);
    }

    public RecoveryCodesResponse enableTwoFactor(Long userId, String code, HttpServletRequest request) {
        TwoFactorSettingsData data = loadSettings(userId);
        SecuritySettings settings = data.toSettings();
        String pendingSecret = settings.getTwoFactorPendingSecret();
        if (isSetupExpiredOrMissing(settings, pendingSecret)) {
            writer.clearPendingSetupIfUnchanged(userId, data);
            throw new InvalidCredentialsException("Invalid authenticator code");
        }

        String secret = authenticatorCredentialService.decryptAuthenticatorSecret(pendingSecret);
        if (!codeVerificationService.verifyAuthenticatorCode(settings, secret, code)) {
            writer.registerFailedAttemptIfUnchanged(userId, data);
            throw new InvalidCredentialsException("Invalid authenticator code");
        }

        List<String> recoveryCodes = authenticatorCredentialService.generateRecoveryCodes();
        settings.setTwoFactorSecret(authenticatorCredentialService.encryptAuthenticatorSecret(secret));
        settings.setTwoFactorPendingSecret(null);
        settings.setTwoFactorPendingExpiresAt(null);
        settings.setTwoFactorBackupCodes(codeVerificationService.hashRecoveryCodes(recoveryCodes));
        settings.setTwoFactorEnabled(true);
        codeVerificationService.resetFailedAttempts(settings);
        AccountChangeActivityEvent activity =
                activity(userId, AccountChangeActivityType.TWO_FACTOR_ENABLED, request);

        if (!writer.updateStateIfUnchanged(userId, data, settings, activity)) {
            throw new InvalidCredentialsException("Invalid authenticator code");
        }
        return new RecoveryCodesResponse(recoveryCodes);
    }

    public RecoveryCodesResponse regenerateRecoveryCodes(Long userId, String code) {
        TwoFactorSettingsData data = loadSettings(userId);
        SecuritySettings settings = data.toSettings();
        if (!verifyAccountCode(settings, code)) {
            writer.updateStateIfUnchanged(userId, data, settings, null);
            throw new InvalidCredentialsException("Invalid authenticator code");
        }

        List<String> recoveryCodes = authenticatorCredentialService.generateRecoveryCodes();
        settings.setTwoFactorBackupCodes(codeVerificationService.hashRecoveryCodes(recoveryCodes));
        codeVerificationService.resetFailedAttempts(settings);
        if (!writer.updateStateIfUnchanged(userId, data, settings, null)) {
            throw new InvalidCredentialsException("Invalid authenticator code");
        }
        return new RecoveryCodesResponse(recoveryCodes);
    }

    public void disableTwoFactor(Long userId, String code, HttpServletRequest request) {
        TwoFactorSettingsData data = loadSettings(userId);
        SecuritySettings settings = data.toSettings();
        if (!verifyAccountCode(settings, code)) {
            writer.updateStateIfUnchanged(userId, data, settings, null);
            throw new InvalidCredentialsException("Invalid authenticator code");
        }

        settings.setTwoFactorEnabled(false);
        settings.setTwoFactorSecret(null);
        settings.setTwoFactorPendingSecret(null);
        settings.setTwoFactorPendingExpiresAt(null);
        settings.setTwoFactorBackupCodes(null);
        settings.setTwoFactorLastUsedStep(null);
        codeVerificationService.resetFailedAttempts(settings);

        AccountChangeActivityEvent activity = activity(userId, AccountChangeActivityType.TWO_FACTOR_DISABLED, request);

        if (!writer.updateStateIfUnchanged(userId, data, settings, activity)) {
            throw new InvalidCredentialsException("Invalid authenticator code");
        }
    }

    private boolean isSetupExpiredOrMissing(SecuritySettings settings, String pendingSecret) {
        return pendingSecret == null || settings.isTwoFactorEnabled() || settings.getTwoFactorPendingExpiresAt() == null
                || settings.getTwoFactorPendingExpiresAt().isBefore(LocalDateTime.now());
    }

    private boolean verifyAccountCode(SecuritySettings settings, String code) {
        if (!settings.isTwoFactorEnabled() || codeVerificationService.isLocked(settings)) {
            return false;
        }

        String secret = authenticatorCredentialService.decryptAuthenticatorSecret(settings.getTwoFactorSecret());
        return codeVerificationService.verifyAuthenticatorCode(settings, secret, code)
                || codeVerificationService.verifyAndConsumeRecoveryCode(settings, code);
    }

    private AccountChangeActivityEvent activity(Long userId, AccountChangeActivityType type,
                                                HttpServletRequest request) {
        String ipAddress = getClientIpAddress(request);
        return new AccountChangeActivityEvent(userId, type, getBrowser(request), ipAddress,
                getLocationFromIp(ipAddress), LocalDateTime.now());
    }

    private TwoFactorSettingsData loadSettings(Long userId) {
        return userRepository.findTwoFactorSettingsByUserId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
    }

}

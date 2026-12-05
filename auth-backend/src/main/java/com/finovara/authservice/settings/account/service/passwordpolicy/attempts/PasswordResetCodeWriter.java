package com.finovara.authservice.settings.account.service.passwordpolicy.attempts;

import com.finovara.authservice.settings.account.model.AccountSettings;
import com.finovara.authservice.settings.account.repository.AccountSettingsRepository;
import com.finovara.authservice.util.settings.account.AccountSettingsManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PasswordResetCodeWriter {

    private final AccountSettingsManager accountSettingsManager;
    private final AccountSettingsRepository accountSettingsRepository;

    @Transactional
    public void saveCode(Long userId, int code, LocalDateTime expiresAt) {
        AccountSettings settings = accountSettingsManager.getAccountSettingsForUpdateByUserId(userId);
        settings.setResetPasswordCode(code);
        settings.setResetPasswordCodeExpiresAt(expiresAt);
        accountSettingsRepository.save(settings);
    }
}

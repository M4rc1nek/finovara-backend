package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AdditionalAuthorizationEmailCodeWriter {

    private final SecuritySettingsRepository securitySettingsRepository;
    private final SecuritySettingsManager securitySettingsManager;

    @Transactional
    public void saveCode(Long userId, Integer code, LocalDateTime expiresAt) {
        SecuritySettings settings = securitySettingsManager.getSecuritySettingsForUpdateOrThrow(userId);
        settings.setAdditionalAuthorizationEmailCode(code);
        settings.setAdditionalAuthorizationEmailCodeExpiresAt(expiresAt);
        securitySettingsRepository.save(settings);
    }

}

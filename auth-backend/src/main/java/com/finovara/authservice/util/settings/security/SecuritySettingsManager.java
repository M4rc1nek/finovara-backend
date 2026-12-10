package com.finovara.authservice.util.settings.security;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.settings.security.SecuritySettingsRepository;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SecuritySettingsManager {

    private final SecuritySettingsRepository securitySettingsRepository;

    public SecuritySettings getSecuritySettingsByUserId(Long userId) {
        return securitySettingsRepository.findByUserId(userId);
    }

    public SecuritySettings getSecuritySettingsForUpdateOrThrow(Long userId) {
        return securitySettingsRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Security settings not found"));
    }
}

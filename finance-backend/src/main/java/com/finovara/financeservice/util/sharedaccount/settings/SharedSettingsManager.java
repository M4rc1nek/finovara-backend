package com.finovara.financeservice.util.sharedaccount.settings;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettings;
import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SharedSettingsManager {
    private final SharedAccountSettingsRepository sharedAccountSettings;

    public SharedAccountSettings getSharedAccountSettingsByUserId(Long userId) {
        return sharedAccountSettings.findByOwnerIdOrMemberId(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Shared account settings not found"));
    }

    public List<SharedAccountSettings> getAllByOwnerIdAndMemberId(Long ownerId, Long memberId) {
        return sharedAccountSettings.findAllByOwnerIdAndMemberId(ownerId, memberId);
    }
}

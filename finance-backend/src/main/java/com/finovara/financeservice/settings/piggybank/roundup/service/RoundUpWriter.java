package com.finovara.financeservice.settings.piggybank.roundup.service;

import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RoundUpWriter {

    private static final String SETTINGS_CHANGED_TOPIC = "settings.changed";

    private final PiggyBankManagerService piggyBankManagerService;
    private final OutboxService outboxService;

    @Transactional
    public void save(Long userId, Long piggyBankId, boolean roundUpActive) {
        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankForUpdateOrThrow(piggyBankId, userId);
        PiggyBankSettings settings = piggyBank.getSettings();
        settings.setRoundUpActive(roundUpActive);

        SettingActivityStatus status = roundUpActive ? SettingActivityStatus.ENABLED : SettingActivityStatus.DISABLED;
        outboxService.save("PiggyBank", piggyBankId.toString(), SETTINGS_CHANGED_TOPIC,
                new SettingsActivityEvent(userId, SettingType.PIGGY_BANK_ROUND_UP, status, LocalDateTime.now()));
    }
}

package com.finovara.financeservice.settings.piggybank.autopayments.service;

import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.autopayments.dto.AutoPaymentsDto;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutoPaymentsWriter {

    private static final String SETTINGS_CHANGED_TOPIC = "settings.changed";

    private final PiggyBankManagerService piggyBankManagerService;
    private final OutboxService outboxService;

    @Transactional
    public void save(Long userId, Long piggyBankId, AutoPaymentsDto dto) {
        updateSettings(userId, piggyBankId, dto);
        SettingActivityStatus status = dto.isAutomationActive() ? SettingActivityStatus.ENABLED : SettingActivityStatus.DISABLED;
        outboxService.save("PiggyBank", piggyBankId.toString(), SETTINGS_CHANGED_TOPIC,
                new SettingsActivityEvent(userId, SettingType.PIGGY_BANK_AUTO_PAYMENTS, status, LocalDateTime.now()));
        log.info("Updated auto-payment settings and queued activity for userId={}, piggyBankId={}, status={}",
                userId, piggyBankId, status);
    }

    @Transactional
    public void create(Long userId, Long piggyBankId, AutoPaymentsDto dto) {
        updateSettings(userId, piggyBankId, dto);
        log.info("Created auto-payment settings for userId={}, piggyBankId={}, active={}",
                userId, piggyBankId, dto.isAutomationActive());
    }

    private void updateSettings(Long userId, Long piggyBankId, AutoPaymentsDto dto) {
        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankForUpdateOrThrow(piggyBankId, userId);
        PiggyBankSettings settings = piggyBank.getSettings();
        settings.setAutomationActive(dto.isAutomationActive());
        settings.setAutomationPercentage(dto.isAutomationActive() ? dto.percentage() : BigDecimal.ZERO);
    }
}

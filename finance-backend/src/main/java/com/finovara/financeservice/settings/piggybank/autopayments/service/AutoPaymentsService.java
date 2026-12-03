package com.finovara.financeservice.settings.piggybank.autopayments.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.util.calculate.CalculatePercentage;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.piggybank.autopayments.dto.AutoPaymentsDto;
import com.finovara.financeservice.settings.piggybank.autopayments.model.PiggyBankAutomationMode;
import com.finovara.financeservice.settings.piggybank.completion.service.GoalCompletionService;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import com.finovara.financeservice.util.wallet.WalletManagerService;
import com.finovara.financeservice.wallet.model.Wallet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutoPaymentsService {

    private static final String SETTINGS_CHANGED_TOPIC = "settings.changed";

    private final WalletManagerService walletManagerService;
    private final PiggyBankRepository piggyBankRepository;
    private final PiggyBankManagerService piggyBankManagerService;
    private final GoalCompletionService goalCompletionService;
    private final OutboxService outboxService;
    private final AutoPaymentsCore autoPaymentsCore;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Transactional
    public void saveAutoPaymentsPiggyBank(Long userId, Long piggyBankId, AutoPaymentsDto autoPaymentsDto) {
        updateAutomationSettings(userId, piggyBankId, autoPaymentsDto);

        SettingActivityStatus status = autoPaymentsDto.isAutomationActive() ? SettingActivityStatus.ENABLED : SettingActivityStatus.DISABLED;
        outboxService.save("PiggyBank", piggyBankId.toString(), SETTINGS_CHANGED_TOPIC,
                new SettingsActivityEvent(userId, SettingType.PIGGY_BANK_AUTO_PAYMENTS, status, LocalDateTime.now()));
        log.info("Updated auto-payment settings and queued activity for userId={}, piggyBankId={}, status={}",
                userId, piggyBankId, status);
    }

    @Transactional(readOnly = true)
    public AutoPaymentsDto getAutomation(Long userId, Long piggyBankId) {
        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankByUserIdOrThrow(piggyBankId, userId);

        PiggyBankSettings piggyBankSettings = piggyBank.getSettings();

        return new AutoPaymentsDto(piggyBankSettings.isAutomationActive(), piggyBankSettings.getAutomationPercentage(), null);
    }

    @Transactional
    public void createAutomation(Long userId, Long piggyBankId, AutoPaymentsDto autoPaymentsDto) {
        updateAutomationSettings(userId, piggyBankId, autoPaymentsDto);
        log.info("Created auto-payment settings for userId={}, piggyBankId={}, active={}",
                userId, piggyBankId, autoPaymentsDto.isAutomationActive());
    }

    private void updateAutomationSettings(Long userId, Long piggyBankId, AutoPaymentsDto autoPaymentsDto) {
        validatePercentage(autoPaymentsDto);
        piggyBankManagerService.checkPiggyBankExistsOrThrow(piggyBankId, userId);
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(autoPaymentsDto.authorizationCode()));

        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankForUpdateOrThrow(piggyBankId, userId);
        PiggyBankSettings piggyBankSettings = piggyBank.getSettings();

        piggyBankSettings.setAutomationActive(autoPaymentsDto.isAutomationActive());
        piggyBankSettings.setAutomationPercentage(autoPaymentsDto.isAutomationActive() ? autoPaymentsDto.percentage() : BigDecimal.ZERO);
    }

    @Transactional
    public void handleRevenuePiggyBankAutomation(Long userId, BigDecimal revenueAmount, PiggyBankAutomationMode mode) {
        Wallet wallet = walletManagerService.getWalletForUpdateOrThrow(userId);
        List<PiggyBank> piggyBanks = piggyBankRepository.findAllByUserIdWithSettings(userId);

        if (piggyBanks.isEmpty()) return;

        for (PiggyBank piggyBank : piggyBanks) {

            PiggyBankSettings settings = piggyBank.getSettings();

            if (!settings.isAutomationActive()) continue;

            BigDecimal automationAmount = CalculatePercentage.calculateValueFromPercentage(revenueAmount, settings.getAutomationPercentage());
            autoPaymentsCore.process(userId, piggyBank, wallet, automationAmount, mode);

        }

        goalCompletionService.handleGoalCompletion(userId);
    }

    private void validatePercentage(AutoPaymentsDto autoPaymentsDto) {
        if (autoPaymentsDto.isAutomationActive() == null) {
            throw new InvalidInputException("Automation active flag is required");
        }
        if (autoPaymentsDto.isAutomationActive()) {
            if (autoPaymentsDto.percentage() == null) {
                throw new InvalidInputException("Percentage is required");
            }
            if (autoPaymentsDto.percentage().signum() <= 0 || autoPaymentsDto.percentage().compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new InvalidInputException("Percentage must be greater than 0 and at most 100");
            }
        }
    }

}

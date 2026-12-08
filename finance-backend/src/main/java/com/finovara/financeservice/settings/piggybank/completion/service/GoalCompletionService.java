package com.finovara.financeservice.settings.piggybank.completion.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.settings.piggybank.completion.dto.GoalCompletionDto;
import com.finovara.financeservice.settings.piggybank.completion.model.GoalCompletionStrategy;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankCheckGoalCompletion;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import com.finovara.financeservice.util.wallet.WalletManagerService;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GoalCompletionService {
    private final WalletManagerService walletManagerService;
    private final PiggyBankManagerService piggyBankManagerService;
    private final PiggyBankRepository piggyBankRepository;
    private final GoalCompletionCore goalCompletionCore;
    private final WalletRepository walletRepository;
    private final RecurringSettingsRepository recurringSettingsRepository;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final GoalCompletionWriter goalCompletionWriter;

    public void setGoalCompletion(Long userId, Long piggyBankId, GoalCompletionDto goalCompletionDto) {
        piggyBankManagerService.checkPiggyBankExistsOrThrow(piggyBankId, userId);
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(goalCompletionDto.authorizationCode()));
        goalCompletionWriter.setStrategy(userId, piggyBankId, goalCompletionDto);
    }

    @Transactional
    public void saveGoalCompletion(Long userId, Long piggyBankId, GoalCompletionDto goalCompletionDto) {
        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankForUpdateOrThrow(piggyBankId, userId);
        PiggyBankSettings piggyBankSettings = piggyBank.getSettings();

        if (piggyBank.getGoalAmount() == null || piggyBank.getGoalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidInputException("Cannot set goal completion strategy for a piggy bank without a goal.");
        }

        piggyBankSettings.setGoalCompletionStrategy(goalCompletionDto.strategy());
        piggyBankRepository.save(piggyBank);

    }

    @Transactional
    public GoalCompletionDto getCompletionDto(Long userId, Long piggyBankId) {
        PiggyBank piggyBank = piggyBankManagerService.getPiggyBankByUserIdOrThrow(piggyBankId, userId);
        PiggyBankSettings piggyBankSettings = piggyBank.getSettings();
        return new GoalCompletionDto(piggyBankSettings.getGoalCompletionStrategy(), null);
    }

    @Transactional
    public void handleGoalCompletion(Long userId) {
        Wallet wallet = walletManagerService.getWalletForUpdateOrThrow(userId);
        List<PiggyBank> piggyBanks = piggyBankRepository.findAllByUserIdWithSettings(userId);
        List<PiggyBank> completedPiggyBanks = piggyBanks.stream()
                .filter(PiggyBankCheckGoalCompletion::isGoalCompleted)
                .toList();
        List<Long> piggyBankIdsToDelete = completedPiggyBanks.stream()
                .filter(piggyBank -> piggyBank.getSettings().getGoalCompletionStrategy()
                        == GoalCompletionStrategy.WITHDRAW_AND_DELETE)
                .map(PiggyBank::getId)
                .toList();
        Map<Long, RecurringSettings> recurringSettingsByPiggyBankId = piggyBankIdsToDelete.isEmpty()
                ? Map.of()
                : recurringSettingsRepository.findAllByPiggyBankIdIn(piggyBankIdsToDelete).stream()
                .collect(Collectors.toMap(RecurringSettings::getPiggyBankId, Function.identity()));

        for (PiggyBank piggyBank : completedPiggyBanks) {
            GoalCompletionStrategy strategy = piggyBank.getSettings().getGoalCompletionStrategy();
            if (strategy == null) {
                strategy = GoalCompletionStrategy.NONE;
            }

            goalCompletionCore.apply(userId, piggyBank, wallet, strategy, recurringSettingsByPiggyBankId.get(piggyBank.getId()));
        }
        walletRepository.save(wallet);
    }
}

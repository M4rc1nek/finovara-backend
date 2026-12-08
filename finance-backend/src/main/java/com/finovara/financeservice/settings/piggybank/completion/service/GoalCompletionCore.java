package com.finovara.financeservice.settings.piggybank.completion.service;

import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.mainaccount.activity.model.TransactionType;
import com.finovara.contracts.mainaccount.activity.model.WalletTransactionReason;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.piggybank.completion.model.GoalCompletionStrategy;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class GoalCompletionCore {

    private final OutboxService outboxService;
    private final PiggyBankRepository piggyBankRepository;
    private final WalletService walletService;

    public void apply(Long userId, PiggyBank piggyBank, Wallet wallet, GoalCompletionStrategy strategy, RecurringSettings recurringSettings) {

        switch (strategy) {
            case NONE -> {
            }

            case WITHDRAW_AND_KEEP -> withdrawAndKeep(userId, piggyBank, wallet);

            case WITHDRAW_AND_DELETE -> withdrawAndDelete(userId, piggyBank, wallet, recurringSettings);
        }
    }

    private void withdrawAndKeep(Long userId, PiggyBank piggyBank, Wallet wallet) {
        BigDecimal amountToTransfer = piggyBank.getAmount();
        transferFunds(piggyBank, wallet);

        outboxService.save("PiggyBank", piggyBank.getId().toString(), "piggybank.transaction.created",
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING,
                        piggyBank.getName(), piggyBank.getGoalType(), piggyBank.getGoalAmount(), null,
                        amountToTransfer, LocalDateTime.now()));
    }

    private void withdrawAndDelete(Long userId, PiggyBank piggyBank, Wallet wallet, RecurringSettings recurringSettings) {
        BigDecimal amountToTransfer = piggyBank.getAmount();

        transferFunds(piggyBank, wallet);

        outboxService.save("PiggyBank", piggyBank.getId().toString(), "piggybank.transaction.created",
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING,
                        piggyBank.getName(), piggyBank.getGoalType(), piggyBank.getGoalAmount(), null,
                        amountToTransfer, LocalDateTime.now()));

        if (recurringSettings != null) {
            recurringSettings.setEnable(false);
            recurringSettings.setPiggyBankId(null);
            recurringSettings.setNextExecutionDate(null);
        }

        outboxService.save("SharedPiggyBank", piggyBank.getId().toString(), "piggybank.transaction.created",
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.DELETED_PIGGY_BANK, piggyBank.getName(), piggyBank.getGoalType(), piggyBank.getGoalAmount(), null, null, LocalDateTime.now()));

        piggyBankRepository.delete(piggyBank);
    }

    private void transferFunds(PiggyBank piggyBank, Wallet wallet) {
        BigDecimal amount = piggyBank.getAmount();

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        wallet.deposit(amount);
        walletService.publishStatusChange(wallet.getUserId(), wallet, TransactionType.DEPOSIT, WalletTransactionReason.PIGGY_BANK_GOAL_COMPLETION, amount);
        piggyBank.setAmount(BigDecimal.ZERO);
    }
}

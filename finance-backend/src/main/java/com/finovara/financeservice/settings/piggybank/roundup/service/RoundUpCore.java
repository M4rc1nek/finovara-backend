package com.finovara.financeservice.settings.piggybank.roundup.service;

import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.mainaccount.activity.model.TransactionType;
import com.finovara.contracts.mainaccount.activity.model.WalletTransactionReason;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.autopayments.model.PiggyBankAutomationMode;
import com.finovara.financeservice.wallet.model.Wallet;
import com.finovara.financeservice.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RoundUpCore {

    private final OutboxService outboxService;
    private final WalletService walletService;

    public void process(Long userId, PiggyBank piggyBank, Wallet wallet, BigDecimal roundUpAmount, PiggyBankAutomationMode mode) {

        switch (mode) {
            case APPLY -> apply(userId, piggyBank, wallet, roundUpAmount);
            case ROLLBACK -> rollback(userId, piggyBank, wallet, roundUpAmount);
        }
    }

    private void apply(Long userId, PiggyBank piggyBank, Wallet wallet, BigDecimal roundUpAmount) {

        if (roundUpAmount.compareTo(BigDecimal.ZERO) <= 0) return;

        piggyBank.setAmount(piggyBank.getAmount().add(roundUpAmount));
        wallet.withdraw(roundUpAmount);
        walletService.publishStatusChange(userId, wallet, TransactionType.WITHDRAWAL,
                WalletTransactionReason.PIGGY_BANK_ROUND_UP, roundUpAmount);

        outboxService.save("PiggyBank", piggyBank.getId().toString(), "piggybank.transaction.created",
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.AMOUNT_ADDED_TO_PIGGY_BANK_BY_SETTING,
                        piggyBank.getName(), piggyBank.getGoalType(), piggyBank.getGoalAmount(), roundUpAmount,
                        null, LocalDateTime.now()));
    }

    private void rollback(Long userId, PiggyBank piggyBank, Wallet wallet, BigDecimal roundUpAmount) {

        BigDecimal amountToRollback = roundUpAmount.min(piggyBank.getAmount());

        if (amountToRollback.compareTo(BigDecimal.ZERO) <= 0) return;

        piggyBank.setAmount(piggyBank.getAmount().subtract(amountToRollback));
        wallet.deposit(amountToRollback);
        walletService.publishStatusChange(userId, wallet, TransactionType.REFUND, WalletTransactionReason.PIGGY_BANK_ROUND_UP, amountToRollback);

        outboxService.save("PiggyBank", piggyBank.getId().toString(), "piggybank.transaction.created",
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING,
                        piggyBank.getName(), piggyBank.getGoalType(), piggyBank.getGoalAmount(), null,
                        amountToRollback, LocalDateTime.now()));
    }
}

package com.finovara.financeservice.settings.piggybank.autopayments.service;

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
public class AutoPaymentsCore {
    private static final String PIGGYBANK_TRANSACTION_CREATED_TOPIC = "piggybank.transaction.created";

    private final OutboxService outboxService;
    private final WalletService walletService;

    public void process(Long userId, PiggyBank piggyBank, Wallet wallet, BigDecimal automationAmount, PiggyBankAutomationMode mode) {
        if (automationAmount.signum() < 0) {
            throw new IllegalArgumentException("Automation amount cannot be negative");
        }
        switch (mode) {
            case APPLY -> apply(userId, piggyBank, wallet, automationAmount);
            case ROLLBACK -> rollback(userId, piggyBank, wallet, automationAmount);
        }
    }

    private void apply(Long userId, PiggyBank piggyBank, Wallet wallet, BigDecimal automationAmount) {
        BigDecimal availableToTransfer = wallet.getBalance().min(automationAmount);
        if (availableToTransfer.signum() <= 0) {
            return;
        }

        piggyBank.setAmount(piggyBank.getAmount().add(availableToTransfer));
        wallet.withdraw(availableToTransfer);
        walletService.publishStatusChange(userId, wallet, TransactionType.WITHDRAWAL,
                WalletTransactionReason.PIGGY_BANK_AUTOMATIC_SAVING, availableToTransfer);

        outboxService.save("PiggyBank", piggyBank.getId().toString(), PIGGYBANK_TRANSACTION_CREATED_TOPIC,
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.AMOUNT_ADDED_TO_PIGGY_BANK_BY_SETTING,
                        piggyBank.getName(), piggyBank.getGoalType(), piggyBank.getGoalAmount(),
                        availableToTransfer, null, LocalDateTime.now()));
    }

    private void rollback(Long userId, PiggyBank piggyBank, Wallet wallet, BigDecimal automationAmount) {
        BigDecimal amountToRollback = automationAmount.min(piggyBank.getAmount());
        if (amountToRollback.signum() <= 0) {
            return;
        }

        piggyBank.setAmount(piggyBank.getAmount().subtract(amountToRollback));
        wallet.deposit(amountToRollback);
        walletService.publishStatusChange(userId, wallet, TransactionType.REFUND,
                WalletTransactionReason.PIGGY_BANK_AUTOMATIC_SAVING, amountToRollback);

        outboxService.save("PiggyBank", piggyBank.getId().toString(), PIGGYBANK_TRANSACTION_CREATED_TOPIC,
                new PiggyBankActivityEvent(userId, PiggyBankActivityType.AMOUNT_REMOVED_FROM_PIGGY_BANK_BY_SETTING,
                        piggyBank.getName(), piggyBank.getGoalType(), piggyBank.getGoalAmount(),
                        null, amountToRollback, LocalDateTime.now()));
    }
}

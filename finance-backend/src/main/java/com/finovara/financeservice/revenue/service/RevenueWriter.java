package com.finovara.financeservice.revenue.service;

import com.finovara.contracts.mainaccount.activity.event.revenue.RevenueActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.RevenueActivityType;
import com.finovara.contracts.mainaccount.activity.model.TransactionType;
import com.finovara.contracts.mainaccount.activity.model.WalletTransactionReason;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.model.RevenueCategory;
import com.finovara.financeservice.revenue.dto.RevenueDto;
import com.finovara.financeservice.revenue.model.Revenue;
import com.finovara.financeservice.revenue.repository.RevenueRepository;
import com.finovara.financeservice.settings.piggybank.autopayments.model.PiggyBankAutomationMode;
import com.finovara.financeservice.settings.piggybank.autopayments.service.AutoPaymentsService;
import com.finovara.financeservice.trash.service.TrashMoverService;
import com.finovara.financeservice.util.transaction.revenue.RevenueManagerService;
import com.finovara.financeservice.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RevenueWriter {

    private final OutboxService outboxService;
    private final RevenueRepository revenueRepository;
    private final WalletService walletService;
    private final RevenueManagerService revenueManagerService;
    private final TrashMoverService trashMoverService;
    private final AutoPaymentsService autoPaymentsService;

    @Transactional
    public Long addRevenue(RevenueDto dto, Long userId) {
        walletService.addBalanceToWallet(userId, dto.amount(), TransactionType.DEPOSIT,
                WalletTransactionReason.REVENUE);
        Revenue revenue = revenueRepository.save(Revenue.builder()
                .amount(dto.amount())
                .category(dto.category())
                .createdAt(LocalDate.now())
                .description(dto.description())
                .userId(userId)
                .build());

        outboxService.save("Revenue", revenue.getId().toString(), "revenue.created",
                new RevenueActivityEvent(userId, RevenueActivityType.ADDED_REVENUE, revenue.getAmount(),
                        revenue.getCategory(), null, null, LocalDateTime.now()));
        autoPaymentsService.handleRevenuePiggyBankAutomation(userId, revenue.getAmount(), PiggyBankAutomationMode.APPLY);
        return revenue.getId();
    }

    @Transactional
    public Long editRevenue(RevenueDto dto, Long revenueId, Long userId) {
        walletService.lockWalletForUpdate(userId);
        Revenue existing = revenueManagerService.getRevenueByUserIdOrThrow(revenueId, userId);
        BigDecimal oldAmount = existing.getAmount();
        BigDecimal newAmount = dto.amount();
        RevenueCategory oldCategory = existing.getCategory();

        autoPaymentsService.handleRevenuePiggyBankAutomation(userId, oldAmount, PiggyBankAutomationMode.ROLLBACK);
        BigDecimal delta = newAmount.subtract(oldAmount);
        if (delta.signum() > 0) {
            walletService.addBalanceToWallet(userId, delta, TransactionType.DEPOSIT, WalletTransactionReason.REVENUE);
        } else if (delta.signum() < 0) {
            walletService.removeBalanceFromWallet(userId, delta.negate(), TransactionType.WITHDRAWAL,
                    WalletTransactionReason.REVENUE);
        }

        existing.setAmount(newAmount);
        existing.setCategory(dto.category());
        existing.setDescription(dto.description());
        outboxService.save("Revenue", revenueId.toString(), "revenue.created",
                new RevenueActivityEvent(userId, RevenueActivityType.EDITED_REVENUE, existing.getAmount(),
                        existing.getCategory(), oldAmount, oldCategory, LocalDateTime.now()));
        autoPaymentsService.handleRevenuePiggyBankAutomation(userId, newAmount, PiggyBankAutomationMode.APPLY);
        return revenueId;
    }

    @Transactional
    public void deleteRevenue(Long revenueId, Long userId) {
        walletService.lockWalletForUpdate(userId);
        Revenue revenue = revenueManagerService.getRevenueByUserIdOrThrow(revenueId, userId);
        trashMoverService.moveRevenueToTrash(revenue, userId, true);
    }
}

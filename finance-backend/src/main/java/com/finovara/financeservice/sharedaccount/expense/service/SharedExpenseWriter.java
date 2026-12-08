package com.finovara.financeservice.sharedaccount.expense.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.exception.unprocessablecontent.MissingRequirementException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.sharedaccount.SharedAccountActivityLogType;
import com.finovara.contracts.sharedaccount.event.activity.SharedAccountActivityLogEvent;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.financeservice.sharedaccount.expense.dto.SharedExpenseRequest;
import com.finovara.financeservice.sharedaccount.expense.model.SharedExpense;
import com.finovara.financeservice.sharedaccount.expense.repository.SharedExpenseRepository;
import com.finovara.financeservice.sharedaccount.limit.model.SharedLimit;
import com.finovara.financeservice.sharedaccount.limit.repository.SharedLimitRepository;
import com.finovara.financeservice.sharedaccount.limit.service.SharedLimitSpendingService;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.settings.expense.largeexpense.service.LargeExpenseNotificationService;
import com.finovara.financeservice.sharedaccount.settings.expense.spendcontrol.service.SpendControlService;
import com.finovara.financeservice.sharedaccount.wallet.service.SharedWalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SharedExpenseWriter {

    private final SharedExpenseRepository sharedExpenseRepository;
    private final SharedWalletService sharedWalletService;
    private final SharedLimitRepository sharedLimitRepository;
    private final SharedLimitSpendingService sharedLimitSpendingService;
    private final SpendControlService spendControlService;
    private final LargeExpenseNotificationService largeExpenseNotificationService;
    private final OutboxService outboxService;

    @Transactional
    public Long addExpense(SharedExpenseRequest request, Long userId, ExpenseCategory category, SharedAccountParticipantsResponse participants, LocalDate today) {
        BigDecimal amount = request.sharedExpenseDto().amount();

        sharedWalletService.lockWalletForUpdate(userId);
        spendControlService.handleSpendControl(userId, amount);

        List<SharedLimit> limits = sharedLimitRepository.findAllByUserId(userId);
        validateLimits(participants, limits, today, today, category, amount, null);
        sharedWalletService.removeBalanceFromWallet(userId, amount);

        SharedExpense saved = sharedExpenseRepository.save(SharedExpense.builder()
                .amount(amount)
                .category(category)
                .createdAt(today)
                .description(request.sharedExpenseDto().description())
                .ownerId(participants.ownerId())
                .memberId(participants.memberId())
                .createdByUserId(userId)
                .build());

        logActivity(participants, userId, saved.getId(), SharedAccountActivityLogType.EXPENSE_CREATED);
        largeExpenseNotificationService.handleLargeNotification(userId, saved);
        return saved.getId();
    }

    @Transactional
    public Long editExpense(SharedExpenseRequest request, Long userId, Long expenseId, ExpenseCategory category, SharedAccountParticipantsResponse participants, LocalDate today) {
        BigDecimal amount = request.sharedExpenseDto().amount();

        sharedWalletService.lockWalletForUpdate(userId);
        SharedExpense existing = getSharedExpenseByUserIdOrThrow(expenseId, userId);

        BigDecimal oldAmount = existing.getAmount();
        List<SharedLimit> limits = sharedLimitRepository.findAllByUserId(userId);
        validateLimits(participants, limits, today, existing.getCreatedAt(), category, amount, existing);
        applyWalletDelta(userId, oldAmount, amount);

        existing.setAmount(amount);
        existing.setCategory(category);
        existing.setDescription(request.sharedExpenseDto().description());
        logActivity(participants, userId, expenseId, SharedAccountActivityLogType.EXPENSE_EDITED);
        return expenseId;
    }

    @Transactional
    public void deleteExpense(Long expenseId, Long userId, SharedAccountParticipantsResponse participants) {
        sharedWalletService.lockWalletForUpdate(userId);
        SharedExpense expense = getSharedExpenseByUserIdOrThrow(expenseId, userId);
        sharedWalletService.addBalanceToWallet(userId, expense.getAmount());
        sharedExpenseRepository.delete(expense);
        logActivity(participants, userId, expenseId, SharedAccountActivityLogType.EXPENSE_DELETED);
    }

    private void applyWalletDelta(Long userId, BigDecimal oldAmount, BigDecimal newAmount) {
        BigDecimal delta = newAmount.subtract(oldAmount);
        if (delta.signum() > 0) {
            sharedWalletService.removeBalanceFromWallet(userId, delta);
        } else if (delta.signum() < 0) {
            sharedWalletService.addBalanceToWallet(userId, delta.negate());
        }
    }

    private void validateLimits(SharedAccountParticipantsResponse participants, List<SharedLimit> limits, LocalDate today,
                                LocalDate expenseDate, ExpenseCategory newCategory, BigDecimal newAmount, SharedExpense oldExpense) {
        if (limits.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> spentByLimitId = sharedLimitSpendingService.calculateSpent(participants, limits, today);

        for (SharedLimit limit : limits) {
            if (!isCountedInLimit(limit, newCategory, expenseDate, today)) {
                continue;
            }

            BigDecimal oldAmountInLimit = oldAmountCountedInLimit(limit, oldExpense, today);
            BigDecimal spent = spentByLimitId.getOrDefault(limit.getId(), BigDecimal.ZERO);
            BigDecimal totalAfterChange = spent.subtract(oldAmountInLimit).add(newAmount);

            if (totalAfterChange.compareTo(limit.getAmount()) > 0) {
                throw new MissingRequirementException(limit.getCategory() == null ? "General limit exceeded" : "Category limit exceeded");
            }
        }
    }

    private boolean isCountedInLimit(SharedLimit limit, ExpenseCategory category, LocalDate expenseDate, LocalDate today) {
        boolean categoryMatches = limit.getCategory() == null || limit.getCategory() == category;
        boolean inCurrentPeriod = !expenseDate.isBefore(limit.getPeriodType().getStartDate(today));
        return categoryMatches && inCurrentPeriod;
    }

    private BigDecimal oldAmountCountedInLimit(SharedLimit limit, SharedExpense oldExpense, LocalDate today) {
        if (oldExpense == null) {
            return BigDecimal.ZERO;
        }
        boolean counted = isCountedInLimit(limit, oldExpense.getCategory(), oldExpense.getCreatedAt(), today);
        return counted ? oldExpense.getAmount() : BigDecimal.ZERO;
    }

    private void logActivity(SharedAccountParticipantsResponse participants, Long userId, Long expenseId, SharedAccountActivityLogType type) {
        outboxService.save("SharedAccountExpense", expenseId.toString(), "shared-account.activity",
                new SharedAccountActivityLogEvent(participants.ownerId(), participants.memberId(), userId, expenseId,
                        type, LocalDateTime.now()));
    }

    private SharedExpense getSharedExpenseByUserIdOrThrow(Long expenseId, Long callerId) {
        return sharedExpenseRepository.findByIdAndOwnerIdOrMemberId(expenseId, callerId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Expense not found"));
    }
}

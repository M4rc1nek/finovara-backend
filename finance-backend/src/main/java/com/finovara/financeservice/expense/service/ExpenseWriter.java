package com.finovara.financeservice.expense.service;

import com.finovara.contracts.exception.unprocessablecontent.MissingRequirementException;
import com.finovara.contracts.mainaccount.activity.event.expense.ExpenseActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.ExpenseActivityType;
import com.finovara.contracts.mainaccount.activity.model.TransactionType;
import com.finovara.contracts.mainaccount.activity.model.WalletTransactionReason;
import com.finovara.contracts.mainaccount.transaction.event.limit.LimitStatsEvent;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.financeservice.expense.dto.ExpenseDto;
import com.finovara.financeservice.expense.dto.ExpenseRequestDto;
import com.finovara.financeservice.expense.model.Expense;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.limit.model.Limit;
import com.finovara.financeservice.util.limit.manager.LimitManagerService;
import com.finovara.financeservice.limit.service.LimitCalculateService;
import com.finovara.financeservice.limit.service.LimitSpendingService;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.service.CountQuantityLimitService;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.dto.CountQuantityLimitDto;
import com.finovara.financeservice.settings.piggybank.autopayments.model.PiggyBankAutomationMode;
import com.finovara.financeservice.settings.piggybank.roundup.service.RoundUpService;
import com.finovara.financeservice.trash.service.TrashMoverService;
import com.finovara.financeservice.util.transaction.expense.ExpenseManagerService;
import com.finovara.financeservice.wallet.service.WalletService;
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
public class ExpenseWriter {

    private static final String LIMIT_STATS_TOPIC = "limit.calculate-stats";

    private final OutboxService outboxService;
    private final ExpenseRepository expenseRepository;
    private final LimitManagerService limitManagerService;
    private final LimitCalculateService limitCalculateService;
    private final LimitSpendingService limitSpendingService;
    private final WalletService walletService;
    private final RoundUpService roundUpService;
    private final CountQuantityLimitService countQuantityLimitService;
    private final ExpenseManagerService expenseManagerService;
    private final TrashMoverService trashMoverService;

    @Transactional
    public Long addExpense(ExpenseRequestDto dto, Long userId, LocalDate today, boolean passwordVerified) {
        ExpenseDto expenseDto = dto.expenseDto();
        walletService.lockWalletForUpdate(userId);

        List<Limit> limits = limitManagerService.getActiveLimitsByUserId(userId);
        validateLimits(limits, today, today, expenseDto.category(), expenseDto.amount(), null);
        CountQuantityLimitDto countQuantityLimitDto = dto.countQuantityLimitDto();
        countQuantityLimitService.markExpenseLimitExceeded(userId, countQuantityLimitDto,
                countQuantityLimitDto.periodType(), dto.confirmPasswordDto(), passwordVerified);

        walletService.removeBalanceFromWallet(userId, expenseDto.amount(), TransactionType.WITHDRAWAL,
                WalletTransactionReason.EXPENSE);

        Expense expense = expenseRepository.save(Expense.builder()
                .amount(expenseDto.amount())
                .category(expenseDto.category())
                .createdAt(today)
                .description(expenseDto.description())
                .userId(userId)
                .build());

        outboxService.save("Expense", expense.getId().toString(), "expense.created",
                new ExpenseActivityEvent(userId, ExpenseActivityType.ADDED_EXPENSE, expense.getAmount(),
                        expense.getCategory(), null, null, LocalDateTime.now()));

        roundUpService.handleExpenseForRoundUp(userId, expense.getId(), PiggyBankAutomationMode.APPLY);
        publishLimitStatsEvents(userId, limits, today);
        return expense.getId();
    }

    @Transactional
    public Long editExpense(ExpenseRequestDto dto, Long userId, Long expenseId, LocalDate today) {
        ExpenseDto expenseDto = dto.expenseDto();
        walletService.lockWalletForUpdate(userId);
        Expense existing = expenseManagerService.getExpenseByUserIdOrThrow(expenseId, userId);

        BigDecimal oldAmount = existing.getAmount();
        ExpenseCategory oldCategory = existing.getCategory();
        List<Limit> limits = limitManagerService.getActiveLimitsByUserId(userId);
        validateLimits(limits, today, existing.getCreatedAt(), expenseDto.category(), expenseDto.amount(), existing);
        applyWalletDelta(userId, oldAmount, expenseDto.amount());
        roundUpService.handleExpenseForRoundUp(userId, expenseId, PiggyBankAutomationMode.ROLLBACK);

        existing.setAmount(expenseDto.amount());
        existing.setCategory(expenseDto.category());
        existing.setDescription(expenseDto.description());

        outboxService.save("Expense", expenseId.toString(), "expense.created",
                new ExpenseActivityEvent(userId, ExpenseActivityType.EDITED_EXPENSE, existing.getAmount(),
                        existing.getCategory(), oldAmount, oldCategory, LocalDateTime.now()));

        roundUpService.handleExpenseForRoundUp(userId, expenseId, PiggyBankAutomationMode.APPLY);
        publishLimitStatsEvents(userId, limits, today);
        return expenseId;
    }

    @Transactional
    public void deleteExpense(Long expenseId, Long userId) {
        walletService.lockWalletForUpdate(userId);
        Expense expense = expenseManagerService.getExpenseByUserIdOrThrow(expenseId, userId);
        trashMoverService.moveExpenseToTrash(expense, userId, true);
        publishLimitStatsEvents(userId, limitManagerService.getActiveLimitsByUserId(userId), LocalDate.now());
    }

    private void applyWalletDelta(Long userId, BigDecimal oldAmount, BigDecimal newAmount) {
        BigDecimal delta = newAmount.subtract(oldAmount);
        if (delta.signum() > 0) {
            walletService.removeBalanceFromWallet(userId, delta, TransactionType.WITHDRAWAL,
                    WalletTransactionReason.EXPENSE);
        } else if (delta.signum() < 0) {
            walletService.addBalanceToWallet(userId, delta.negate(), TransactionType.REFUND,
                    WalletTransactionReason.EXPENSE);
        }
    }

    private void validateLimits(List<Limit> limits, LocalDate today, LocalDate expenseDate,
                                ExpenseCategory newCategory, BigDecimal newAmount, Expense oldExpense) {
        if (limits.isEmpty()) {
            return;
        }
        Map<Long, BigDecimal> spentByLimitId = limitSpendingService.calculateSpent(limits, today);

        for (Limit limit : limits) {
            if (!isCountedInLimit(limit, newCategory, expenseDate, today)) {
                continue;
            }

            BigDecimal spent = spentByLimitId.get(limit.getId());
            BigDecimal oldAmountInLimit = oldAmountCountedInLimit(limit, oldExpense, today);
            BigDecimal totalAfterChange = spent.subtract(oldAmountInLimit).add(newAmount);
            if (totalAfterChange.compareTo(limit.getAmount()) > 0) {
                throw new MissingRequirementException(limit.getCategory() == null
                        ? "General limit exceeded" : "Category limit exceeded");
            }
        }
    }

    private boolean isCountedInLimit(Limit limit, ExpenseCategory category, LocalDate expenseDate, LocalDate today) {
        boolean categoryMatches = limit.getCategory() == null || limit.getCategory() == category;
        boolean inCurrentPeriod = !expenseDate.isBefore(limit.getPeriodType().getStartDate(today));
        return categoryMatches && inCurrentPeriod;
    }

    private BigDecimal oldAmountCountedInLimit(Limit limit, Expense oldExpense, LocalDate today) {
        if (oldExpense == null) {
            return BigDecimal.ZERO;
        }
        boolean counted = isCountedInLimit(limit, oldExpense.getCategory(), oldExpense.getCreatedAt(), today);
        return counted ? oldExpense.getAmount() : BigDecimal.ZERO;
    }

    private void publishLimitStatsEvents(Long userId, List<Limit> limits, LocalDate today) {
        if (limits.isEmpty()) {
            return;
        }
        limitCalculateService.calculateLimitStats(limits, today).forEach(stats ->
                outboxService.save("Limit", stats.limitId().toString(), LIMIT_STATS_TOPIC,
                        new LimitStatsEvent(userId, stats.limitId(), stats.percentage(), stats.periodType())));
    }
}

package com.finovara.financeservice.settings.finances.expense.quantitylimit.service;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.contracts.util.PeriodType;
import com.finovara.financeservice.exception.conflict.QuantityLimitOperationException;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.dto.CountQuantityLimitDto;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.validator.CountQuantityLimitValidator;
import com.finovara.financeservice.util.settings.SettingsManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class CountQuantityLimitService {

    private final SettingsManager settingsManager;
    private final ExpenseRepository expenseRepository;
    private final AuthBackendClient authBackendClient;
    private final CountQuantityLimitValidator countQuantityLimitValidator;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final CountQuantityLimitWriter countQuantityLimitWriter;

    public void saveCountQuantityLimit(Long userId, CountQuantityLimitDto dto) {
        ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(dto.authorizationCode()));

        if (dto.expenseCountLimitEnabled()) {
            long countedExpenses = countExpensesInPeriod(userId, dto.periodType());
            if (dto.numberOfQuantityLimit() < countedExpenses) {
                throw new QuantityLimitOperationException("You cannot add a limit " + dto.numberOfQuantityLimit()
                        + ", because you have already " + countedExpenses + " expenses in that period");
            }
        }

        countQuantityLimitWriter.save(userId, dto, expenseSettings.getPeriodType() != dto.periodType());
    }

    public boolean checkExpenseLimitExceeded(Long userId, CountQuantityLimitDto dto, PeriodType periodType,
                                             ConfirmPasswordDto confirmPasswordDto) {
        ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);

        if (!expenseSettings.isCountQuantityLimitEnabled()) {
            return false;
        }

        long countedExpenses = countExpensesInPeriod(userId, periodType);
        if (countedExpenses + 1 > dto.numberOfQuantityLimit()) {

            countQuantityLimitValidator.validateEmergencyMode(countedExpenses, confirmPasswordDto, expenseSettings);

            authBackendClient.verifyPassword(userId, confirmPasswordDto);
            return true;
        }
        return false;
    }

    public void handleExpenseLimitExceeded(Long userId, CountQuantityLimitDto dto, PeriodType periodType, ConfirmPasswordDto confirmPasswordDto) {
        boolean passwordVerified = checkExpenseLimitExceeded(userId, dto, periodType, confirmPasswordDto);
        countQuantityLimitWriter.markEmergencyModeUsed(userId, dto, periodType, confirmPasswordDto, passwordVerified);
    }

    public void markExpenseLimitExceeded(Long userId, CountQuantityLimitDto dto, PeriodType periodType,
                                         ConfirmPasswordDto confirmPasswordDto, boolean passwordVerified) {
        countQuantityLimitWriter.markEmergencyModeUsed(userId, dto, periodType, confirmPasswordDto, passwordVerified);
    }

    @Transactional
    public CountQuantityLimitDto getCountQuantityLimit(Long userId) {
        ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);

        return new CountQuantityLimitDto(expenseSettings.isCountQuantityLimitEnabled(), expenseSettings.getPeriodType(), expenseSettings.getNumberOfQuantityLimit(), null);
    }

    private long countExpensesInPeriod(Long userId, PeriodType periodType) {
        LocalDate today = LocalDate.now();
        LocalDate start = periodType.getStartDate(today);

        return expenseRepository.countExpensesByUserIdAndCreatedAtBetween(userId, start, today);
    }

}

package com.finovara.financeservice.settings.finances.expense.controlamount.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.settings.finances.expense.controlamount.dto.ControlAmountDto;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.util.settings.SettingsManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ControlAmountService {

    private final SettingsManager settingsManager;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final ControlAmountWriter controlAmountWriter;

    public void saveExpenseAmountControl(Long userId, ControlAmountDto controlAmountDto) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(controlAmountDto.authorizationCode()));

        BigDecimal blockedAmount = Optional.ofNullable(controlAmountDto.blockedAmount()).orElse(BigDecimal.ZERO);
        controlAmountWriter.save(userId, controlAmountDto.expenseAmountThresholdEnabled(), blockedAmount);
    }

    @Transactional(readOnly = true)
    public ControlAmountDto getExpenseAmountControl(Long userId) {
        ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);

        return new ControlAmountDto(expenseSettings.isAmountThresholdEnabled(), expenseSettings.getBlockedAmount(), null);
    }

    public void handleExpenseAmountControl(Long userId, BigDecimal newAmount) {
        ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);

        BigDecimal blockedAmount = Optional.ofNullable(expenseSettings.getBlockedAmount()).orElse(BigDecimal.ZERO);

        if (expenseSettings.isAmountThresholdEnabled() && newAmount.compareTo(blockedAmount) > 0) {
            throw new InvalidInputException("You have exceeded the amount, your amount: " + newAmount + " , amount blocked: " + blockedAmount);

        }
    }
}

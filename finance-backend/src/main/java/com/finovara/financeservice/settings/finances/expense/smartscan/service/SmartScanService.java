package com.finovara.financeservice.settings.finances.expense.smartscan.service;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.financeservice.expense.dto.ExpenseScanData;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.settings.finances.expense.model.ExpenseSettings;
import com.finovara.financeservice.settings.finances.expense.smartscan.dto.SmartScanDto;
import com.finovara.financeservice.settings.finances.expense.smartscan.dto.SmartScanMode;
import com.finovara.financeservice.util.settings.ExpenseAnomalyDetector;
import com.finovara.financeservice.util.settings.SettingsManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmartScanService {

    private static final int SCAN_INTERVAL = 5;
    private static final BigDecimal ANOMALY_MULTIPLIER = BigDecimal.valueOf(3);

    private final SettingsManager settingsManager;
    private final ExpenseRepository expenseRepository;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final ExpenseAnomalyDetector expenseAnomalyDetector;
    private final SmartScanWriter smartScanWriter;

    @Value("${expense.settings.smart-scan.expense-count}")
    private int pageSize;

    public void saveSmartScan(Long userId, SmartScanDto smartScanDto) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(smartScanDto.authorizationCode()));
        smartScanWriter.save(userId, smartScanDto.smartScanEnabled());
    }

    @Transactional(readOnly = true)
    public SmartScanDto getSmartScan(Long userId) {
        ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);

        return new SmartScanDto(expenseSettings.isSmartScanEnabled(), null);
    }

    public void handleSmartScan(Long userId, ConfirmPasswordDto confirmPasswordDto, BigDecimal newExpenseAmount, SmartScanMode mode) {
        ExpenseSettings expenseSettings = settingsManager.getExpenseSettingsByUserId(userId);

        if (!expenseSettings.isSmartScanEnabled()) return;

        boolean shouldScan = calculateQuantityExpense(userId, mode);

        if (!shouldScan) return;

        BigDecimal expenseAnomalyThreshold = calculateAnomalyThreshold(userId);

        if (newExpenseAmount.compareTo(expenseAnomalyThreshold) > 0) {
            expenseAnomalyDetector.requirePasswordConfirmation(userId, confirmPasswordDto, authBackendClient);
        }
    }

    private boolean calculateQuantityExpense(Long userId, SmartScanMode mode) {
        long expenseCount = expenseRepository.countExpensesByUserId(userId);

        return switch (mode) {
            case ADD -> (expenseCount + 1) % SCAN_INTERVAL == 0;
            case EDIT -> expenseCount % SCAN_INTERVAL == 0;
        };
    }

    private BigDecimal calculateAnomalyThreshold(Long userId) {
        List<ExpenseScanData> expenses = expenseRepository.findLatestExpenseAmountsByUserId(
                userId, PageRequest.of(0, pageSize));
        List<BigDecimal> amounts = expenses.stream().map(ExpenseScanData::amount).toList();

        return expenseAnomalyDetector.calculateAnomalyThreshold(amounts, ANOMALY_MULTIPLIER);
    }
}

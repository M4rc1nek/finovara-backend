package com.finovara.financeservice.expense.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.exception.unprocessablecontent.MissingRequirementException;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.user.datadeletable.UserDataDeletable;
import com.finovara.financeservice.expense.dto.ExpenseDto;
import com.finovara.financeservice.expense.dto.ExpenseRequestDto;
import com.finovara.financeservice.expense.mapper.ExpenseMapper;
import com.finovara.financeservice.expense.model.Expense;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.riskverification.service.RiskGuardService;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.service.CountQuantityLimitService;
import com.finovara.financeservice.settings.finances.expense.quantitylimit.dto.CountQuantityLimitDto;
import com.finovara.financeservice.settings.finances.expense.controlamount.service.ControlAmountService;
import com.finovara.financeservice.settings.finances.expense.smartscan.dto.SmartScanMode;
import com.finovara.financeservice.settings.finances.expense.smartscan.service.SmartScanService;
import com.finovara.financeservice.util.transaction.TransactionOrigin;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExpenseService implements UserDataDeletable {

    private final ExpenseRepository expenseRepository;
    private final CountQuantityLimitService countQuantityLimitService;
    private final ControlAmountService controlAmountService;
    private final SmartScanService smartScanService;
    private final ExpenseMapper expenseMapper;
    private final ExpenseWriter expenseWriter;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final RiskGuardService riskGuardService;

    @Value("${finance.pagination.page-size}")
    private int pageSize;

    @CacheEvict(value = "expense:suggestion", key = "#userId")
    public Long addExpense(ExpenseRequestDto dto, Long userId, HttpServletRequest servletRequest, TransactionOrigin origin) {
        ExpenseDto expenseDto = dto.expenseDto();
        validateAmount(expenseDto.amount());
        CountQuantityLimitDto countQuantityLimitDto = dto.countQuantityLimitDto();
        if (countQuantityLimitDto == null) {
            throw new MissingRequirementException("Expense quantity limit configuration is required");
        }

        if (origin == TransactionOrigin.USER_MANUAL) {
            riskGuardService.guard(userId, RiskTriggerType.EXPENSE, expenseDto.amount(), expenseDto.category().name(),
                    authBackendClient.getUserEmail(userId), dto.riskVerificationSourceEventId(), servletRequest);
            authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(dto.confirmAuthorizationCodeDto()));
        }

        boolean passwordVerified = countQuantityLimitService.checkExpenseLimitExceeded(userId, countQuantityLimitDto,
                countQuantityLimitDto.periodType(), dto.confirmPasswordDto());
        smartScanService.handleSmartScan(userId, dto.confirmPasswordDto(), expenseDto.amount(), SmartScanMode.ADD);
        controlAmountService.handleExpenseAmountControl(userId, expenseDto.amount());
        Long expenseId = expenseWriter.addExpense(dto, userId, LocalDate.now(), passwordVerified);
        log.info("Created expense expenseId={} userId={} origin={}", expenseId, userId, origin);
        return expenseId;
    }

    @CacheEvict(value = "expense:suggestion", key = "#userId")
    public Long editExpense(ExpenseRequestDto dto, Long userId, Long expenseId, HttpServletRequest servletRequest) {
        ExpenseDto expenseDto = dto.expenseDto();
        validateAmount(expenseDto.amount());

        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(dto.confirmAuthorizationCodeDto()));
        riskGuardService.guard(userId, RiskTriggerType.EXPENSE, expenseDto.amount(), expenseDto.category().name(),
                authBackendClient.getUserEmail(userId), dto.riskVerificationSourceEventId(), servletRequest);
        smartScanService.handleSmartScan(userId, dto.confirmPasswordDto(), expenseDto.amount(),
                SmartScanMode.EDIT);
        controlAmountService.handleExpenseAmountControl(userId, expenseDto.amount());
        Long updatedExpenseId = expenseWriter.editExpense(dto, userId, expenseId, LocalDate.now());
        log.info("Updated expense expenseId={} userId={}", updatedExpenseId, userId);
        return updatedExpenseId;
    }

    @Transactional(readOnly = true)
    public List<ExpenseDto> getExpense(Long userId, int page) {
        return expenseRepository.findAllByUserId(userId, PageRequest.of(page, pageSize)).stream()
                .map(expenseMapper::mapExpenseToDto)
                .toList();
    }

    @CacheEvict(value = "expense:suggestion", key = "#userId")
    public void deleteExpense(Long expenseId, Long userId, String authorizationCode) {
        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));

        expenseWriter.deleteExpense(expenseId, userId);
        log.info("Deleted expense expenseId={} userId={}", expenseId, userId);
    }

    @Override
    @Transactional
    public void deleteByUserId(Long userId) {
        List<Expense> expenses = expenseRepository.findAllByUserId(userId);
        expenseRepository.deleteAll(expenses);
        log.info("Deleted expenses for userId={}", userId);
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ONE) < 0) {
            throw new InvalidInputException("Expense amount must be positive");
        }
    }

}

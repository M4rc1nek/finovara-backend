package com.finovara.financeservice.sharedaccount.expense.service;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.financeservice.sharedaccount.expense.dto.SharedExpenseDto;
import com.finovara.financeservice.sharedaccount.expense.dto.SharedExpenseRequest;
import com.finovara.financeservice.sharedaccount.expense.dto.SharedExpenseResponse;
import com.finovara.financeservice.sharedaccount.expense.mapper.SharedExpenseMapper;
import com.finovara.financeservice.sharedaccount.expense.model.SharedExpense;
import com.finovara.financeservice.sharedaccount.expense.repository.SharedExpenseRepository;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsResponse;
import com.finovara.financeservice.sharedaccount.participants.SharedAccountParticipantsService;
import com.finovara.financeservice.sharedaccount.settings.expense.analysis.dto.ExpenseAnalysisMode;
import com.finovara.financeservice.sharedaccount.settings.expense.analysis.service.ExpenseAnalysisService;
import com.finovara.financeservice.util.sharedaccount.SharedUsernameResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SharedExpenseService {

    private final SharedExpenseRepository sharedExpenseRepository;
    private final SharedAccountParticipantsService sharedAccountParticipantsService;
    private final ExpenseAnalysisService expenseAnalysisService;
    private final SharedExpenseMapper sharedExpenseMapper;
    private final SharedUsernameResolver usernameResolver;
    private final SharedExpenseWriter sharedExpenseWriter;

    @Value("${finance.pagination.page-size}")
    private int pageSize;

    public SharedExpenseResponse addExpense(SharedExpenseRequest request, Long userId) {
        ExpenseCategory category = request.sharedExpenseDto().category();
        BigDecimal amount = request.sharedExpenseDto().amount();
        validateAmount(amount);

        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        String createdByUsername = usernameResolver.resolve(List.of(userId)).get(userId);
        expenseAnalysisService.handleExpenseAnalysis(userId, request.confirmPasswordDto(), amount, ExpenseAnalysisMode.ADD);

        Long expenseId = sharedExpenseWriter.addExpense(request, userId, category, participants, LocalDate.now());
        log.info("Created shared expense expenseId={} userId={}", expenseId, userId);
        return new SharedExpenseResponse(expenseId, userId, createdByUsername);
    }

    public Long editExpense(SharedExpenseRequest request, Long userId, Long expenseId) {
        ExpenseCategory category = request.sharedExpenseDto().category();
        BigDecimal amount = request.sharedExpenseDto().amount();
        validateAmount(amount);

        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        expenseAnalysisService.handleExpenseAnalysis(userId, request.confirmPasswordDto(), amount, ExpenseAnalysisMode.EDIT);
        Long updatedExpenseId = sharedExpenseWriter.editExpense(
                request, userId, expenseId, category, participants, LocalDate.now());
        log.info("Updated shared expense expenseId={} userId={}", updatedExpenseId, userId);
        return updatedExpenseId;
    }

    public List<SharedExpenseDto> getExpense(Long userId, int page) {
        List<SharedExpense> expenses = sharedExpenseRepository.findAllByOwnerIdOrMemberId(userId, PageRequest.of(page, pageSize));
        return mapToDtos(expenses);
    }

    private List<SharedExpenseDto> mapToDtos(List<SharedExpense> expenses) {
        Map<Long, String> usernameById = usernameResolver.resolve(
                expenses.stream().map(SharedExpense::getCreatedByUserId).collect(Collectors.toSet()));

        return expenses.stream()
                .map(expense -> sharedExpenseMapper.mapToDto(expense, usernameById.get(expense.getCreatedByUserId())))
                .toList();
    }

    public void deleteExpense(Long expenseId, Long userId) {
        SharedAccountParticipantsResponse participants = sharedAccountParticipantsService.getParticipants(userId);
        sharedExpenseWriter.deleteExpense(expenseId, userId, participants);
        log.info("Deleted shared expense expenseId={} userId={}", expenseId, userId);
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ONE) < 0) {
            throw new InvalidInputException("Expense amount must be positive");
        }
    }
}

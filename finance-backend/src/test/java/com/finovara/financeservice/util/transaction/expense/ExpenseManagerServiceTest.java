package com.finovara.financeservice.util.transaction.expense;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.financeservice.expense.model.Expense;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseManagerServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @InjectMocks
    private ExpenseManagerService expenseManagerService;

    private final Long EXPENSE_ID = 1L;
    private final Long USER_ID = 2L;

    @Nested
    class GetExpenseByUserIdOrThrow {

        @Test
        void shouldReturnExpenseWhenRepositoryFindsIt() {
            Expense expense = new Expense();
            when(expenseRepository.findByIdAndUserIdAndDeletedAtIsNull(EXPENSE_ID, USER_ID)).thenReturn(Optional.of(expense));

            Expense result = expenseManagerService.getExpenseByUserIdOrThrow(EXPENSE_ID, USER_ID);

            assertEquals(expense, result);
            verify(expenseRepository).findByIdAndUserIdAndDeletedAtIsNull(EXPENSE_ID, USER_ID);
        }

        @Test
        void shouldThrowExceptionWhenExpenseDoesNotExistForUser() {
            when(expenseRepository.findByIdAndUserIdAndDeletedAtIsNull(EXPENSE_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> expenseManagerService.getExpenseByUserIdOrThrow(EXPENSE_ID, USER_ID));

            verify(expenseRepository).findByIdAndUserIdAndDeletedAtIsNull(EXPENSE_ID, USER_ID);
        }

        @Test
        void shouldReturnExpenseWhenRequestedById() {
            Expense expense = new Expense();
            when(expenseRepository.findByIdAndUserIdAndDeletedAtIsNull(EXPENSE_ID, USER_ID)).thenReturn(Optional.of(expense));

            Expense result = expenseManagerService.getExpenseByUserIdOrThrow(EXPENSE_ID, USER_ID);

            assertEquals(expense, result);
        }

        @Test
        void shouldThrowExceptionWhenExpenseIsNotFoundById() {
            when(expenseRepository.findByIdAndUserIdAndDeletedAtIsNull(EXPENSE_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class, () -> expenseManagerService.getExpenseByUserIdOrThrow(EXPENSE_ID, USER_ID));
        }
    }
}
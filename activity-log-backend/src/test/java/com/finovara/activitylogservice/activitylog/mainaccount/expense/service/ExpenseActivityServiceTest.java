package com.finovara.activitylogservice.activitylog.mainaccount.expense.service;

import com.finovara.activitylogservice.activitylog.mainaccount.expense.dto.ExpenseActivityDto;
import com.finovara.activitylogservice.activitylog.mainaccount.expense.dto.ExpenseActivityFilterDto;
import com.finovara.activitylogservice.activitylog.mainaccount.expense.mapper.ExpenseActivityMapper;
import com.finovara.activitylogservice.activitylog.mainaccount.expense.model.ExpenseActivity;
import com.finovara.activitylogservice.activitylog.mainaccount.expense.repository.ExpenseActivityRepository;
import com.finovara.contracts.mainaccount.activity.event.expense.ExpenseActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.ExpenseActivityType;
import com.finovara.contracts.util.SortType;
import com.finovara.contracts.util.model.ExpenseCategory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseActivityServiceTest {

    private static final Long USER_ID = 1L;
    private static final LocalDateTime OCCURRED_AT = LocalDateTime.of(2026, 5, 25, 10, 0);

    @Mock
    private ExpenseActivityRepository expenseActivityRepository;

    @Mock
    private ExpenseActivityMapper expenseActivityMapper;

    @InjectMocks
    private ExpenseActivityService expenseActivityService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(expenseActivityService, "pageSize", 10);
    }

    @Nested
    class FilterExpenseActivity {

        @Test
        void shouldReturnFilteredExpensesWhenMatchingActivitiesExist() {
            ExpenseActivityFilterDto filter = new ExpenseActivityFilterDto(
                    ExpenseActivityType.ADDED_EXPENSE,
                    new BigDecimal("100.00"),
                    new BigDecimal("90.00"),
                    ExpenseCategory.FOOD,
                    ExpenseCategory.TRANSPORT,
                    LocalDate.of(2026, 5, 25)
            );
            ExpenseActivity activity = ExpenseActivity.builder().userId(USER_ID).build();
            ExpenseActivityDto dto = new ExpenseActivityDto(
                    ExpenseActivityType.ADDED_EXPENSE,
                    new BigDecimal("100.00"),
                    new BigDecimal("90.00"),
                    ExpenseCategory.FOOD,
                    ExpenseCategory.TRANSPORT,
                    OCCURRED_AT
            );

            when(expenseActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), any(Pageable.class)))
                    .thenReturn(List.of(activity));
            when(expenseActivityMapper.mapToExpenseActivity(activity)).thenReturn(dto);

            List<ExpenseActivityDto> result = expenseActivityService.filterExpenseActivity(USER_ID, filter, 1);

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(expenseActivityRepository).findFilteredActivities(eq(USER_ID), eq(filter), eq(filter.createdAt()), pageableCaptor.capture());
            assertEquals(List.of(dto), result);
            assertEquals(1, pageableCaptor.getValue().getPageNumber());
            assertEquals(10, pageableCaptor.getValue().getPageSize());
        }

        @Test
        void shouldReturnEmptyListWhenNoExpensesMatchFilter() {
            ExpenseActivityFilterDto filter = new ExpenseActivityFilterDto(null, null, null, null, null, null);
            when(expenseActivityRepository.findFilteredActivities(eq(USER_ID), eq(filter), eq(null), any(Pageable.class))).thenReturn(List.of());

            List<ExpenseActivityDto> result = expenseActivityService.filterExpenseActivity(USER_ID, filter, 0);

            assertTrue(result.isEmpty());
            verifyNoInteractions(expenseActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenFilterPageIsNegative() {
            ExpenseActivityFilterDto filter = new ExpenseActivityFilterDto(null, null, null, null, null, null);

            assertThrows(IllegalArgumentException.class, () -> expenseActivityService.filterExpenseActivity(USER_ID, filter, -1));
        }
    }

    @Nested
    class DeleteByUserId {

        @Test
        void shouldDeleteActivitiesWhenUserIdHasActivities() {
            expenseActivityService.deleteByUserId(USER_ID);

            verify(expenseActivityRepository).findAllByUserId(USER_ID);
            verify(expenseActivityRepository).deleteAll(anyList());
        }
    }

    @Nested
    class HandleEvent {

        @Test
        void shouldSaveActivityWithEventValues() {
            ExpenseActivityEvent event = new ExpenseActivityEvent(
                    USER_ID,
                    ExpenseActivityType.EDITED_EXPENSE,
                    new BigDecimal("200.00"),
                    ExpenseCategory.FOOD,
                    new BigDecimal("150.00"),
                    ExpenseCategory.TRANSPORT,
                    OCCURRED_AT
            );

            expenseActivityService.handleEvent(event);

            ArgumentCaptor<ExpenseActivity> captor = ArgumentCaptor.forClass(ExpenseActivity.class);
            verify(expenseActivityRepository).save(captor.capture());

            ExpenseActivity activity = captor.getValue();
            assertEquals(USER_ID, activity.getUserId());
            assertEquals(event.type(), activity.getType());
            assertEquals(event.amount(), activity.getAmount());
            assertEquals(event.category(), activity.getCategory());
            assertEquals(event.previousAmount(), activity.getPreviousAmount());
            assertEquals(event.previousCategory(), activity.getPreviousCategory());
            assertEquals(OCCURRED_AT, activity.getCreatedAt());
        }
    }

    @Nested
    class GetExpenseActivity {

        @Test
        void shouldReturnMappedActivitiesWhenUserHasActivities() {
            ExpenseActivity activity = ExpenseActivity.builder().userId(USER_ID).build();
            ExpenseActivityDto dto = new ExpenseActivityDto(
                    ExpenseActivityType.ADDED_EXPENSE,
                    new BigDecimal("100.00"),
                    null,
                    ExpenseCategory.FOOD,
                    null,
                    OCCURRED_AT
            );

            when(expenseActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of(activity));
            when(expenseActivityMapper.mapToExpenseActivity(activity)).thenReturn(dto);

            List<ExpenseActivityDto> result = expenseActivityService.getExpenseActivity(USER_ID, SortType.NEWEST, 1);

            assertEquals(List.of(dto), result);
            verify(expenseActivityRepository).findByUserId(eq(USER_ID), any(Pageable.class));
            verify(expenseActivityMapper).mapToExpenseActivity(activity);
        }

        @Test
        void shouldReturnEmptyListWhenUserHasNoActivities() {
            when(expenseActivityRepository.findByUserId(eq(USER_ID), any(Pageable.class))).thenReturn(List.of());

            List<ExpenseActivityDto> result = expenseActivityService.getExpenseActivity(USER_ID, SortType.OLDEST, 1);

            assertTrue(result.isEmpty());
            verifyNoInteractions(expenseActivityMapper);
        }

        @Test
        void shouldThrowExceptionWhenPageIsNegative() {
            assertThrows(IllegalArgumentException.class, () -> expenseActivityService.getExpenseActivity(USER_ID, SortType.NEWEST, -1));
        }
    }
}

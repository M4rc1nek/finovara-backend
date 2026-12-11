package com.finovara.financeservice.trash.service.deletion;

import com.finovara.contracts.mainaccount.activity.event.expense.ExpenseActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.limit.LimitActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.revenue.RevenueActivityEvent;
import com.finovara.contracts.mainaccount.activity.event.wallet.WalletStatusActivityEvent;
import com.finovara.contracts.exception.conflict.TrashItemsNoLongerExistException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.PeriodType;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.contracts.util.model.RevenueCategory;
import com.finovara.financeservice.expense.model.Expense;
import com.finovara.financeservice.expense.repository.ExpenseRepository;
import com.finovara.financeservice.limit.model.Limit;
import com.finovara.financeservice.limit.repository.LimitRepository;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.revenue.model.Revenue;
import com.finovara.financeservice.revenue.repository.RevenueRepository;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.trash.model.TrashEntityType;
import com.finovara.financeservice.trash.model.TrashItem;
import com.finovara.financeservice.wallet.reservation.model.FundReservation;
import com.finovara.financeservice.wallet.reservation.repository.FundReservationRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrashPermanentDeletionStrategyTest {

    private static final Long FIRST_ID = 1L;
    private static final Long SECOND_ID = 2L;
    private static final Long USER_ID = 10L;
    private static final BigDecimal AMOUNT = BigDecimal.TEN;
    private static final List<Long> REQUESTED_IDS = List.of(FIRST_ID, SECOND_ID);

    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private LimitRepository limitRepository;
    @Mock
    private RevenueRepository revenueRepository;
    @Mock
    private RecurringSettingsRepository recurringSettingsRepository;
    @Mock
    private PiggyBankRepository piggyBankRepository;
    @Mock
    private FundReservationRepository fundReservationRepository;
    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private ExpensePermanentDeletionStrategy expenseStrategy;
    @InjectMocks
    private LimitPermanentDeletionStrategy limitStrategy;
    @InjectMocks
    private RevenuePermanentDeletionStrategy revenueStrategy;
    @InjectMocks
    private ReservationPermanentDeletionStrategy reservationStrategy;
    @InjectMocks
    private PiggyBankPermanentDeletionStrategy piggyBankStrategy;

    @Nested
    class Supports {

        @Test
        void shouldSupportOnlyMatchingEntityTypesWhenCheckingStrategies() {
            assertTrue(expenseStrategy.supports(TrashEntityType.EXPENSE));
            assertFalse(expenseStrategy.supports(TrashEntityType.REVENUE));
            assertTrue(limitStrategy.supports(TrashEntityType.LIMIT));
            assertFalse(limitStrategy.supports(TrashEntityType.EXPENSE));
            assertTrue(revenueStrategy.supports(TrashEntityType.REVENUE));
            assertFalse(revenueStrategy.supports(TrashEntityType.EXPENSE));
            assertTrue(reservationStrategy.supports(TrashEntityType.RESERVATION));
            assertFalse(reservationStrategy.supports(TrashEntityType.EXPENSE));
            assertTrue(piggyBankStrategy.supports(TrashEntityType.PIGGY_BANK));
            assertFalse(piggyBankStrategy.supports(TrashEntityType.EXPENSE));
        }
    }

    @Nested
    class Delete {

        @Test
        void shouldDeleteExpenseAndPublishActivityWhenDeletingOneExpense() {
            Expense expense = Expense.builder()
                    .id(FIRST_ID)
                    .userId(USER_ID)
                    .amount(AMOUNT)
                    .category(ExpenseCategory.FOOD)
                    .build();
            TrashItem item = createItem(TrashEntityType.EXPENSE, FIRST_ID);
            when(expenseRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(FIRST_ID)))
                    .thenReturn(List.of(expense));

            expenseStrategy.delete(item);

            verify(outboxService).save(eq("Expense"), eq(FIRST_ID.toString()), eq("trash.expense.activity"),
                    any(ExpenseActivityEvent.class));
            verify(expenseRepository).deleteAllInBatch(List.of(expense));
        }

        @Test
        void shouldDeleteLimitAndPublishActivityWhenDeletingOneLimit() {
            Limit limit = Limit.builder()
                    .id(FIRST_ID)
                    .userId(USER_ID)
                    .periodType(PeriodType.MONTHLY)
                    .amount(AMOUNT)
                    .build();
            TrashItem item = createItem(TrashEntityType.LIMIT, FIRST_ID);
            when(limitRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(FIRST_ID)))
                    .thenReturn(List.of(limit));

            limitStrategy.delete(item);

            verify(outboxService).save(eq("Limit"), eq(FIRST_ID.toString()), eq("trash.limit.activity"),
                    any(LimitActivityEvent.class));
            verify(limitRepository).deleteAllInBatch(List.of(limit));
        }

        @Test
        void shouldDeleteRevenueAndPublishActivityWhenDeletingOneRevenue() {
            Revenue revenue = Revenue.builder()
                    .id(FIRST_ID)
                    .userId(USER_ID)
                    .amount(AMOUNT)
                    .category(RevenueCategory.SALARY)
                    .build();
            TrashItem item = createItem(TrashEntityType.REVENUE, FIRST_ID);
            when(revenueRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(FIRST_ID)))
                    .thenReturn(List.of(revenue));

            revenueStrategy.delete(item);

            verify(outboxService).save(eq("Revenue"), eq(FIRST_ID.toString()), eq("trash.revenue.activity"),
                    any(RevenueActivityEvent.class));
            verify(revenueRepository).deleteAllInBatch(List.of(revenue));
        }

        @Test
        void shouldDeleteReservationAndPublishActivityWhenDeletingOneReservation() {
            FundReservation reservation = FundReservation.builder()
                    .id(FIRST_ID)
                    .amount(AMOUNT)
                    .build();
            TrashItem item = createItem(TrashEntityType.RESERVATION, FIRST_ID);
            when(fundReservationRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(FIRST_ID)))
                    .thenReturn(List.of(reservation));

            reservationStrategy.delete(item);

            verify(outboxService).save(eq("FundReservation"), eq(FIRST_ID.toString()), eq("trash.reservation.activity"),
                    any(WalletStatusActivityEvent.class));
            verify(fundReservationRepository).deleteAllInBatch(List.of(reservation));
        }
    }

    @Nested
    class DeleteAll {

        @Test
        void shouldDeleteExpensesAndPublishActivitiesWhenAllExpensesExist() {
            Expense first = Expense.builder().id(FIRST_ID).userId(USER_ID).amount(AMOUNT).category(ExpenseCategory.FOOD).build();
            Expense second = Expense.builder().id(SECOND_ID).userId(USER_ID).amount(AMOUNT).category(ExpenseCategory.FOOD).build();
            List<TrashItem> items = createItems(TrashEntityType.EXPENSE);
            when(expenseRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(first, second));

            expenseStrategy.deleteAll(items);

            verify(outboxService).save(eq("Expense"), eq(FIRST_ID.toString()), eq("trash.expense.activity"),
                    any(ExpenseActivityEvent.class));
            verify(outboxService).save(eq("Expense"), eq(SECOND_ID.toString()), eq("trash.expense.activity"),
                    any(ExpenseActivityEvent.class));
            verify(expenseRepository).deleteAllInBatch(List.of(first, second));
        }

        @Test
        void shouldDeleteLimitsAndPublishActivitiesWhenAllLimitsExist() {
            Limit first = Limit.builder().id(FIRST_ID).userId(USER_ID).periodType(PeriodType.MONTHLY).amount(AMOUNT).build();
            Limit second = Limit.builder().id(SECOND_ID).userId(USER_ID).periodType(PeriodType.MONTHLY).amount(AMOUNT).build();
            List<TrashItem> items = createItems(TrashEntityType.LIMIT);
            when(limitRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(first, second));

            limitStrategy.deleteAll(items);

            verify(outboxService).save(eq("Limit"), eq(FIRST_ID.toString()), eq("trash.limit.activity"),
                    any(LimitActivityEvent.class));
            verify(outboxService).save(eq("Limit"), eq(SECOND_ID.toString()), eq("trash.limit.activity"),
                    any(LimitActivityEvent.class));
            verify(limitRepository).deleteAllInBatch(List.of(first, second));
        }

        @Test
        void shouldDeleteRevenuesAndPublishActivitiesWhenAllRevenuesExist() {
            Revenue first = Revenue.builder().id(FIRST_ID).userId(USER_ID).amount(AMOUNT).category(RevenueCategory.SALARY).build();
            Revenue second = Revenue.builder().id(SECOND_ID).userId(USER_ID).amount(AMOUNT).category(RevenueCategory.SALARY).build();
            List<TrashItem> items = createItems(TrashEntityType.REVENUE);
            when(revenueRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(first, second));

            revenueStrategy.deleteAll(items);

            verify(outboxService).save(eq("Revenue"), eq(FIRST_ID.toString()), eq("trash.revenue.activity"),
                    any(RevenueActivityEvent.class));
            verify(outboxService).save(eq("Revenue"), eq(SECOND_ID.toString()), eq("trash.revenue.activity"),
                    any(RevenueActivityEvent.class));
            verify(revenueRepository).deleteAllInBatch(List.of(first, second));
        }

        @Test
        void shouldDeleteReservationsAndPublishActivitiesWhenAllReservationsExist() {
            FundReservation first = FundReservation.builder().id(FIRST_ID).amount(AMOUNT).build();
            FundReservation second = FundReservation.builder().id(SECOND_ID).amount(AMOUNT).build();
            List<TrashItem> items = createItems(TrashEntityType.RESERVATION);
            when(fundReservationRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(first, second));

            reservationStrategy.deleteAll(items);

            verify(outboxService).save(eq("FundReservation"), eq(FIRST_ID.toString()), eq("trash.reservation.activity"),
                    any(WalletStatusActivityEvent.class));
            verify(outboxService).save(eq("FundReservation"), eq(SECOND_ID.toString()), eq("trash.reservation.activity"),
                    any(WalletStatusActivityEvent.class));
            verify(fundReservationRepository).deleteAllInBatch(List.of(first, second));
        }

        @Test
        void shouldThrowExceptionWhenExpenseStrategyReturnsUnexpectedIdsWithMatchingCount() {
            when(expenseRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(Expense.builder().id(FIRST_ID).build(), Expense.builder().id(3L).build()));

            assertMissingIds(expenseStrategy, TrashEntityType.EXPENSE);
        }

        @Test
        void shouldThrowExceptionWhenLimitStrategyReturnsUnexpectedIdsWithMatchingCount() {
            when(limitRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(Limit.builder().id(FIRST_ID).build(), Limit.builder().id(3L).build()));

            assertMissingIds(limitStrategy, TrashEntityType.LIMIT);
        }

        @Test
        void shouldThrowExceptionWhenRevenueStrategyReturnsUnexpectedIdsWithMatchingCount() {
            when(revenueRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(Revenue.builder().id(FIRST_ID).build(), Revenue.builder().id(3L).build()));

            assertMissingIds(revenueStrategy, TrashEntityType.REVENUE);
        }

        @Test
        void shouldThrowExceptionWhenReservationStrategyReturnsUnexpectedIdsWithMatchingCount() {
            when(fundReservationRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(FundReservation.builder().id(FIRST_ID).build(), FundReservation.builder().id(3L).build()));

            assertMissingIds(reservationStrategy, TrashEntityType.RESERVATION);
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankStrategyReturnsUnexpectedIdsWithMatchingCount() {
            when(recurringSettingsRepository.findAllByPiggyBankIdInForUpdate(REQUESTED_IDS)).thenReturn(List.of());
            when(piggyBankRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                    .thenReturn(List.of(PiggyBank.builder().id(FIRST_ID).build(), PiggyBank.builder().id(3L).build()));

            assertMissingIds(piggyBankStrategy, TrashEntityType.PIGGY_BANK);
        }
    }

    private List<TrashItem> createItems(TrashEntityType entityType) {
        return REQUESTED_IDS.stream().map(id -> createItem(entityType, id)).toList();
    }

    private TrashItem createItem(TrashEntityType entityType, Long entityId) {
        return TrashItem.builder().entityType(entityType).entityId(entityId).userId(USER_ID).build();
    }

    private void assertMissingIds(TrashPermanentDeletionStrategy strategy, TrashEntityType entityType) {
        TrashItemsNoLongerExistException exception =
                assertThrows(TrashItemsNoLongerExistException.class, () -> strategy.deleteAll(createItems(entityType)));

        assertEquals("Trash items no longer exist: type=" + entityType.name() + ", ids=[2]", exception.getMessage());
    }
}

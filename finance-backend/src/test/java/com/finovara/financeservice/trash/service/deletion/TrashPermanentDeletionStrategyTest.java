package com.finovara.financeservice.trash.service.deletion;

import com.finovara.contracts.exception.conflict.TrashItemsNoLongerExistException;
import com.finovara.contracts.outbox.OutboxService;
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
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TrashPermanentDeletionStrategyTest {

    private static final List<Long> REQUESTED_IDS = List.of(1L, 2L);

    @Test
    void expenseStrategyReportsMissingIdEvenWhenFoundCountMatchesRequestedCount() {
        ExpenseRepository repository = mock(ExpenseRepository.class);
        when(repository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                .thenReturn(List.of(Expense.builder().id(1L).build(), Expense.builder().id(3L).build()));

        assertMissingIds(new ExpensePermanentDeletionStrategy(repository, mock(OutboxService.class)),
                TrashEntityType.EXPENSE);
    }

    @Test
    void limitStrategyReportsMissingIdEvenWhenFoundCountMatchesRequestedCount() {
        LimitRepository repository = mock(LimitRepository.class);
        when(repository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                .thenReturn(List.of(Limit.builder().id(1L).build(), Limit.builder().id(3L).build()));

        assertMissingIds(new LimitPermanentDeletionStrategy(repository, mock(OutboxService.class)),
                TrashEntityType.LIMIT);
    }

    @Test
    void revenueStrategyReportsMissingIdEvenWhenFoundCountMatchesRequestedCount() {
        RevenueRepository repository = mock(RevenueRepository.class);
        when(repository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                .thenReturn(List.of(Revenue.builder().id(1L).build(), Revenue.builder().id(3L).build()));

        assertMissingIds(new RevenuePermanentDeletionStrategy(repository, mock(OutboxService.class)),
                TrashEntityType.REVENUE);
    }

    @Test
    void reservationStrategyReportsMissingIdEvenWhenFoundCountMatchesRequestedCount() {
        FundReservationRepository repository = mock(FundReservationRepository.class);
        when(repository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS))
                .thenReturn(List.of(FundReservation.builder().id(1L).build(), FundReservation.builder().id(3L).build()));

        assertMissingIds(new ReservationPermanentDeletionStrategy(repository, mock(OutboxService.class)),
                TrashEntityType.RESERVATION);
    }

    @Test
    void piggyBankStrategyReportsMissingIdEvenWhenFoundCountMatchesRequestedCount() {
        RecurringSettingsRepository recurringSettingsRepository = mock(RecurringSettingsRepository.class);
        when(recurringSettingsRepository.findAllByPiggyBankIdInForUpdate(REQUESTED_IDS)).thenReturn(List.of());
        PiggyBankRepository repository = mock(PiggyBankRepository.class);
        PiggyBank first = new PiggyBank();
        first.setId(1L);
        PiggyBank unexpected = new PiggyBank();
        unexpected.setId(3L);
        when(repository.findAllByIdInAndDeletedAtIsNotNullForUpdate(REQUESTED_IDS)).thenReturn(List.of(first, unexpected));

        assertMissingIds(new PiggyBankPermanentDeletionStrategy(
                        repository, recurringSettingsRepository, mock(OutboxService.class)),
                TrashEntityType.PIGGY_BANK);
    }

    private void assertMissingIds(TrashPermanentDeletionStrategy strategy, TrashEntityType entityType) {
        List<TrashItem> items = REQUESTED_IDS.stream()
                .map(id -> TrashItem.builder().entityType(entityType).entityId(id).userId(10L).build())
                .toList();

        TrashItemsNoLongerExistException exception =
                assertThrows(TrashItemsNoLongerExistException.class, () -> strategy.deleteAll(items));

        assertEquals("Trash items no longer exist: type=" + entityType.name() + ", ids=[2]",
                exception.getMessage());
    }
}

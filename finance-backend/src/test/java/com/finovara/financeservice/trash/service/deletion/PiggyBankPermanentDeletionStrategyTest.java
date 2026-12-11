package com.finovara.financeservice.trash.service.deletion;

import com.finovara.contracts.exception.conflict.TrashItemsNoLongerExistException;
import com.finovara.contracts.mainaccount.activity.event.piggybank.PiggyBankActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.piggybank.repository.PiggyBankRepository;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.trash.model.TrashEntityType;
import com.finovara.financeservice.trash.model.TrashItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PiggyBankPermanentDeletionStrategyTest {

    private static final Long PIGGY_BANK_ID = 10L;
    private static final Long RECURRING_SETTINGS_ID = 20L;

    @Mock
    private PiggyBankRepository piggyBankRepository;
    @Mock
    private RecurringSettingsRepository recurringSettingsRepository;
    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private PiggyBankPermanentDeletionStrategy strategy;

    private TrashItem item;
    private PiggyBank piggyBank;
    private RecurringSettings recurringSettings;

    @BeforeEach
    void setUp() {
        item = TrashItem.builder().entityType(TrashEntityType.PIGGY_BANK).entityId(PIGGY_BANK_ID).build();
        piggyBank = PiggyBank.builder().id(PIGGY_BANK_ID).deletedAt(LocalDateTime.now()).build();
        recurringSettings = RecurringSettings.builder()
                .id(RECURRING_SETTINGS_ID)
                .piggyBankId(PIGGY_BANK_ID)
                .enable(true)
                .build();
    }

    @Nested
    class DeleteAll {
        @Test
        void shouldUnlinkRecurringSettingsWhenDeletingLoadedPiggyBanks() {
            when(recurringSettingsRepository.findAllByPiggyBankIdInForUpdate(List.of(PIGGY_BANK_ID)))
                    .thenReturn(List.of(recurringSettings));
            when(piggyBankRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(PIGGY_BANK_ID)))
                    .thenReturn(List.of(piggyBank));

            strategy.deleteAll(List.of(item));

            InOrder inOrder = inOrder(recurringSettingsRepository, piggyBankRepository);
            inOrder.verify(recurringSettingsRepository).findAllByPiggyBankIdInForUpdate(List.of(PIGGY_BANK_ID));
            inOrder.verify(piggyBankRepository).findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(PIGGY_BANK_ID));
            inOrder.verify(piggyBankRepository).findAllByIdInWithSettingsAndGoalPlanner(List.of(PIGGY_BANK_ID));
            inOrder.verify(recurringSettingsRepository).saveAll(List.of(recurringSettings));
            inOrder.verify(piggyBankRepository).deleteAll(List.of(piggyBank));
            assertFalse(recurringSettings.isEnable());

            ArgumentCaptor<PiggyBankActivityEvent> eventCaptor = ArgumentCaptor.forClass(PiggyBankActivityEvent.class);
            verify(outboxService).save(eq("PiggyBank"), eq(PIGGY_BANK_ID.toString()),
                    eq("trash.piggybank.activity"), eventCaptor.capture());
            assertEquals(PiggyBankActivityType.PERMANENTLY_DELETED, eventCaptor.getValue().type());
        }

        @Test
        void shouldThrowExceptionWhenPiggyBankIsMissingWithoutDeleting() {
            when(piggyBankRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(PIGGY_BANK_ID)))
                    .thenReturn(List.of());

            assertThrows(TrashItemsNoLongerExistException.class, () -> strategy.deleteAll(List.of(item)));

            verify(piggyBankRepository, never()).findAllByIdInWithSettingsAndGoalPlanner(List.of(PIGGY_BANK_ID));
            verify(piggyBankRepository, never()).deleteAll(List.of(piggyBank));
            verify(recurringSettingsRepository, never()).saveAll(List.of(recurringSettings));
        }

        @Test
        void shouldReportOnlyMissingIdsWhenFoundAndRequestedCountsMatch() {
            Long otherPiggyBankId = PIGGY_BANK_ID + 1;
            TrashItem otherItem = TrashItem.builder()
                    .entityType(TrashEntityType.PIGGY_BANK)
                    .entityId(otherPiggyBankId)
                    .build();
            PiggyBank otherPiggyBank = PiggyBank.builder().id(otherPiggyBankId).build();
            when(recurringSettingsRepository.findAllByPiggyBankIdInForUpdate(List.of(PIGGY_BANK_ID, otherPiggyBankId)))
                    .thenReturn(List.of());
            when(piggyBankRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(PIGGY_BANK_ID, otherPiggyBankId)))
                    .thenReturn(List.of(otherPiggyBank));

            TrashItemsNoLongerExistException exception = assertThrows(TrashItemsNoLongerExistException.class,
                    () -> strategy.deleteAll(List.of(item, otherItem)));

            assertEquals("Trash items no longer exist: type=PIGGY_BANK, ids=[10]", exception.getMessage());
            verify(piggyBankRepository, never()).findAllByIdInWithSettingsAndGoalPlanner(List.of(PIGGY_BANK_ID, otherPiggyBankId));
            verify(piggyBankRepository, never()).deleteAll(List.of(otherPiggyBank));
        }
    }

    @Nested
    class Delete {

        @Test
        void shouldDeletePiggyBankWhenTrashItemIsProvided() {
            when(recurringSettingsRepository.findAllByPiggyBankIdInForUpdate(List.of(PIGGY_BANK_ID)))
                    .thenReturn(List.of(recurringSettings));
            when(piggyBankRepository.findAllByIdInAndDeletedAtIsNotNullForUpdate(List.of(PIGGY_BANK_ID)))
                    .thenReturn(List.of(piggyBank));

            strategy.delete(item);

            verify(piggyBankRepository).deleteAll(List.of(piggyBank));
            verify(recurringSettingsRepository).saveAll(List.of(recurringSettings));
        }
    }

    @Nested
    class Supports {

        @Test
        void shouldReturnTrueWhenEntityTypeIsPiggyBank() {
            assertTrue(strategy.supports(TrashEntityType.PIGGY_BANK));
        }

        @Test
        void shouldReturnFalseWhenEntityTypeIsNotPiggyBank() {
            assertFalse(strategy.supports(TrashEntityType.EXPENSE));
        }
    }
}

package com.finovara.financeservice.settings.finances.recurring.processor;

import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.PeriodType;
import com.finovara.contracts.util.model.RecurringType;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import com.finovara.financeservice.settings.finances.recurring.service.execution.RecurringExecutionContext;
import com.finovara.financeservice.settings.finances.recurring.service.execution.RecurringExecutionResult;
import com.finovara.financeservice.settings.finances.recurring.service.execution.RecurringExecutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecurringOccurrenceWriterTest {

    private static final Long SETTINGS_ID = 10L;
    private static final Long USER_ID = 1L;
    private static final BigDecimal AMOUNT = BigDecimal.valueOf(150);
    private static final PeriodType PERIOD_TYPE = PeriodType.values()[0];
    private static final LocalDate DATE_1 = LocalDate.of(2025, 1, 1);
    private static final LocalDate DATE_2 = PERIOD_TYPE.addPeriod(DATE_1);
    private static final LocalDate TODAY = DATE_1;

    @Mock
    private RecurringSettingsRepository recurringSettingsRepository;

    @Mock
    private RecurringExecutionService recurringExecutionService;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private RecurringOccurrenceWriter writer;

    private RecurringSettings settings;
    private RecurringExecutionContext context;

    @BeforeEach
    void setUp() {
        settings = RecurringSettings.builder()
                .id(SETTINGS_ID)
                .enable(true)
                .type(RecurringType.EXPENSE)
                .amount(AMOUNT)
                .userId(USER_ID)
                .periodType(PERIOD_TYPE)
                .nextExecutionDate(DATE_1)
                .skippedNotificationSent(false)
                .pendingSkippedCount(0)
                .build();
        context = new RecurringExecutionContext(null, null, List.of(), false);
    }

    @Nested
    class ProcessNext {

        @BeforeEach
        void setUp() {
            when(recurringSettingsRepository.findDueByIdForUpdateSkipLocked(SETTINGS_ID, TODAY))
                    .thenAnswer(invocation -> settings.isEnable()
                            && settings.getNextExecutionDate() != null
                            && !settings.getNextExecutionDate().isAfter(TODAY)
                            ? Optional.of(settings)
                            : Optional.empty());
        }

        @Test
        void shouldExecuteOccurrenceAndAdvanceScheduleWhenOccurrenceIsDue() {
            when(recurringExecutionService.prepareContext(settings)).thenReturn(context);
            when(recurringExecutionService.execute(settings, DATE_1, context))
                    .thenReturn(RecurringExecutionResult.EXECUTED);

            boolean processed = writer.processNext(SETTINGS_ID, TODAY);

            assertTrue(processed);
            assertEquals(DATE_2, settings.getNextExecutionDate());
            assertFalse(settings.isSkippedNotificationSent());
            verify(recurringExecutionService).execute(settings, DATE_1, context);
        }

        @Test
        void shouldPersistSkippedProgressWhenAdvancingSchedule() {
            when(recurringExecutionService.prepareContext(settings)).thenReturn(context);
            when(recurringExecutionService.execute(settings, DATE_1, context))
                    .thenReturn(RecurringExecutionResult.SKIPPED);

            boolean processed = writer.processNext(SETTINGS_ID, TODAY);

            assertTrue(processed);
            assertEquals(1, settings.getPendingSkippedCount());
            assertEquals(DATE_1, settings.getPendingLastSkippedDate());
            assertEquals(DATE_2, settings.getNextExecutionDate());
        }

        @Test
        void shouldClearNextDateWhenOccurrenceFallsAfterEndDate() {
            settings.setEndDate(DATE_1.minusDays(1));

            boolean processed = writer.processNext(SETTINGS_ID, TODAY);

            assertFalse(processed);
            assertNull(settings.getNextExecutionDate());
            verifyNoInteractions(recurringExecutionService);
        }

        @Test
        void shouldClearNextDateWhenEndDateIsReached() {
            when(recurringExecutionService.prepareContext(settings)).thenReturn(context);
            settings.setEndDate(DATE_1);
            when(recurringExecutionService.execute(settings, DATE_1, context))
                    .thenReturn(RecurringExecutionResult.EXECUTED);

            boolean processed = writer.processNext(SETTINGS_ID, TODAY);

            assertTrue(processed);
            assertEquals(null, settings.getNextExecutionDate());
        }

        @Test
        void shouldStopScheduleWhenExecutionDisablesRecurringSettings() {
            when(recurringExecutionService.prepareContext(settings)).thenReturn(context);
            doAnswer(invocation -> {
                settings.setEnable(false);
                return RecurringExecutionResult.EXECUTED;
            }).when(recurringExecutionService).execute(settings, DATE_1, context);

            writer.processNext(SETTINGS_ID, TODAY);

            assertEquals(null, settings.getNextExecutionDate());
        }

        @Test
        void shouldNotAdvanceScheduleWhenExecutionFails() {
            when(recurringExecutionService.prepareContext(settings)).thenReturn(context);
            when(recurringExecutionService.execute(settings, DATE_1, context))
                    .thenThrow(new IllegalStateException("execution failed"));

            assertThrows(IllegalStateException.class, () -> writer.processNext(SETTINGS_ID, TODAY));

            assertEquals(DATE_1, settings.getNextExecutionDate());
            assertEquals(0, settings.getPendingSkippedCount());
        }

        @Test
        void shouldDoNothingWhenNoDueSettingsExist() {
            settings.setEnable(false);

            boolean processed = writer.processNext(SETTINGS_ID, TODAY);

            assertFalse(processed);
            verifyNoInteractions(recurringExecutionService);
        }
    }

    @Nested
    class FinishBatch {

        @Test
        void shouldPublishSkippedEventAndClearProgressWhenScheduleIsExhausted() {
            when(recurringSettingsRepository.findByIdForUpdate(SETTINGS_ID)).thenReturn(Optional.of(settings));
            settings.setPendingSkippedCount(3);
            settings.setPendingLastSkippedDate(DATE_1);

            writer.finishBatch(SETTINGS_ID);

            verify(outboxService).save(eq("RecurringSettings"), eq(SETTINGS_ID.toString()),
                    eq("notification.recurring-transaction-skipped"), any());
            assertTrue(settings.isSkippedNotificationSent());
            assertEquals(0, settings.getPendingSkippedCount());
            assertEquals(null, settings.getPendingLastSkippedDate());
        }

        @Test
        void shouldClearProgressWithoutRepublishingWhenNotificationWasAlreadySent() {
            when(recurringSettingsRepository.findByIdForUpdate(SETTINGS_ID)).thenReturn(Optional.of(settings));
            settings.setSkippedNotificationSent(true);
            settings.setPendingSkippedCount(2);
            settings.setPendingLastSkippedDate(DATE_1);

            writer.finishBatch(SETTINGS_ID);

            verifyNoInteractions(outboxService);
            assertTrue(settings.isSkippedNotificationSent());
            assertEquals(0, settings.getPendingSkippedCount());
            assertEquals(null, settings.getPendingLastSkippedDate());
        }

        @Test
        void shouldNotPublishEventWhenThereAreNoSkippedOccurrences() {
            when(recurringSettingsRepository.findByIdForUpdate(SETTINGS_ID)).thenReturn(Optional.of(settings));
            writer.finishBatch(SETTINGS_ID);

            verifyNoInteractions(outboxService);
        }

        @Test
        void shouldDoNothingWhenSettingsHaveBeenRemoved() {
            when(recurringSettingsRepository.findByIdForUpdate(SETTINGS_ID)).thenReturn(Optional.empty());

            writer.finishBatch(SETTINGS_ID);

            verifyNoInteractions(outboxService);
        }
    }
}

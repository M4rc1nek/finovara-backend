package com.finovara.financeservice.settings.finances.recurring.processor;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecurringTransactionProcessTest {

    private static final Long SETTINGS_ID = 10L;
    private static final LocalDate TODAY = LocalDate.of(2025, 1, 1);

    @Mock
    private RecurringOccurrenceWriter recurringOccurrenceWriter;

    @InjectMocks
    private RecurringTransactionProcess process;

    @Nested
    class ProcessSingle {

        @Test
        void shouldFinishBatchWhenNoOccurrenceIsDue() {
            when(recurringOccurrenceWriter.processNext(SETTINGS_ID, TODAY)).thenReturn(false);

            process.processSingle(SETTINGS_ID, TODAY);

            verify(recurringOccurrenceWriter).processNext(SETTINGS_ID, TODAY);
            verify(recurringOccurrenceWriter).finishBatch(SETTINGS_ID);
        }

        @Test
        void shouldProcessDueOccurrencesWhenBatchContainsMultipleItems() {
            when(recurringOccurrenceWriter.processNext(SETTINGS_ID, TODAY)).thenReturn(true, true, false);

            process.processSingle(SETTINGS_ID, TODAY);

            verify(recurringOccurrenceWriter, times(3)).processNext(SETTINGS_ID, TODAY);
            verify(recurringOccurrenceWriter).finishBatch(SETTINGS_ID);
        }

        @Test
        void shouldLimitOccurrencesWhenBatchExceedsMaximum() {
            when(recurringOccurrenceWriter.processNext(SETTINGS_ID, TODAY)).thenReturn(true);

            process.processSingle(SETTINGS_ID, TODAY);

            verify(recurringOccurrenceWriter, times(100)).processNext(SETTINGS_ID, TODAY);
            verify(recurringOccurrenceWriter).finishBatch(SETTINGS_ID);
        }

        @Test
        void shouldNotFinishBatchWhenOccurrenceProcessingFails() {
            when(recurringOccurrenceWriter.processNext(SETTINGS_ID, TODAY)).thenThrow(new IllegalStateException("failure"));

            assertThrows(IllegalStateException.class, () -> process.processSingle(SETTINGS_ID, TODAY));

            verify(recurringOccurrenceWriter, never()).finishBatch(SETTINGS_ID);
        }
    }
}

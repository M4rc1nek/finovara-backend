package com.finovara.financeservice.settings.finances.recurring.service.support;

import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.PeriodType;
import com.finovara.contracts.util.model.ExpenseCategory;
import com.finovara.contracts.util.model.RecurringType;
import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecurringSettingsWriterTest {

    private static final Long USER_ID = 1L;
    private static final Long SETTINGS_ID = 5L;
    private static final LocalDate START_DATE = LocalDate.of(2025, 1, 1);
    private static final LocalDate END_DATE = LocalDate.of(2025, 12, 31);

    @Mock
    private RecurringSettingsRepository recurringSettingsRepository;

    @Mock
    private OutboxService outboxService;

    @Nested
    class Save {

        @Test
        void shouldCopyCandidateFieldsAndPublishEventWhenSettingsAreSaved() {
            RecurringSettings candidate = RecurringSettings.builder()
                    .id(SETTINGS_ID)
                    .userId(USER_ID)
                    .type(RecurringType.EXPENSE)
                    .enable(true)
                    .amount(BigDecimal.valueOf(100))
                    .expenseCategory(ExpenseCategory.FOOD)
                    .periodType(PeriodType.values()[0])
                    .startDate(START_DATE)
                    .endDate(END_DATE)
                    .build();
            RecurringSettings managed = RecurringSettings.builder()
                    .id(SETTINGS_ID)
                    .userId(USER_ID)
                    .type(RecurringType.EXPENSE)
                    .build();
            when(recurringSettingsRepository.findByUserIdAndTypeForUpdate(USER_ID, RecurringType.EXPENSE))
                    .thenReturn(Optional.of(managed));
            RecurringSettingsSupport recurringSettingsSupport =
                    new RecurringSettingsSupport(recurringSettingsRepository, outboxService);
            RecurringSettingsWriter recurringSettingsWriter =
                    new RecurringSettingsWriter(recurringSettingsSupport, recurringSettingsRepository);

            recurringSettingsWriter.save(candidate, SettingType.EXPENSE_RECURRING);

            assertEquals(candidate.getExpenseCategory(), managed.getExpenseCategory());
            assertEquals(candidate.getAmount(), managed.getAmount());
            assertEquals(candidate.getPeriodType(), managed.getPeriodType());
            assertEquals(START_DATE, managed.getNextExecutionDate());
            assertEquals(END_DATE, managed.getEndDate());
            verify(recurringSettingsRepository).findByUserIdAndTypeForUpdate(USER_ID, RecurringType.EXPENSE);
            verify(recurringSettingsRepository).save(managed);
            verify(outboxService).save(eq("RecurringSettings"), eq(SETTINGS_ID.toString()), eq("settings.changed"), any());
        }
    }
}

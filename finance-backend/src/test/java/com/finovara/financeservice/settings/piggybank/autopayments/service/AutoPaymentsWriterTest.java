package com.finovara.financeservice.settings.piggybank.autopayments.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.autopayments.dto.AutoPaymentsDto;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AutoPaymentsWriterTest {

    private static final Long USER_ID = 1L;
    private static final Long PIGGY_BANK_ID = 2L;

    @Mock
    private PiggyBankManagerService piggyBankManagerService;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private AutoPaymentsWriter autoPaymentsWriter;

    private PiggyBank piggyBank;

    @BeforeEach
    void setUp() {
        piggyBank = new PiggyBank();
        piggyBank.setSettings(new PiggyBankSettings());
        when(piggyBankManagerService.getPiggyBankForUpdateOrThrow(PIGGY_BANK_ID, USER_ID))
                .thenReturn(piggyBank);
    }

    @Nested
    class Save {

        @Test
        void shouldUpdateSettingsAndQueueEnabledActivityWhenAutomationIsEnabled() {
            AutoPaymentsDto dto = new AutoPaymentsDto(true, BigDecimal.TEN, null);

            autoPaymentsWriter.save(USER_ID, PIGGY_BANK_ID, dto);

            assertTrue(piggyBank.getSettings().isAutomationActive());
            assertEquals(BigDecimal.TEN, piggyBank.getSettings().getAutomationPercentage());
            verify(outboxService).save(eq("PiggyBank"), eq(PIGGY_BANK_ID.toString()), eq("settings.changed"),
                    any(SettingsActivityEvent.class));
        }

        @Test
        void shouldResetPercentageAndQueueDisabledActivityWhenAutomationIsDisabled() {
            AutoPaymentsDto dto = new AutoPaymentsDto(false, null, null);

            autoPaymentsWriter.save(USER_ID, PIGGY_BANK_ID, dto);

            assertFalse(piggyBank.getSettings().isAutomationActive());
            assertEquals(BigDecimal.ZERO, piggyBank.getSettings().getAutomationPercentage());
        }
    }

    @Nested
    class Create {

        @Test
        void shouldUpdateSettingsWithoutQueueingActivityWhenCreatingAutomation() {
            AutoPaymentsDto dto = new AutoPaymentsDto(true, BigDecimal.TEN, null);

            autoPaymentsWriter.create(USER_ID, PIGGY_BANK_ID, dto);

            assertTrue(piggyBank.getSettings().isAutomationActive());
            verify(outboxService, never())
                    .save(eq("PiggyBank"), eq(PIGGY_BANK_ID.toString()), eq("settings.changed"), any());
        }
    }
}

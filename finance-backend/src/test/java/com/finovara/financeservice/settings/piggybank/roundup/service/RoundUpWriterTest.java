package com.finovara.financeservice.settings.piggybank.roundup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.financeservice.piggybank.model.PiggyBank;
import com.finovara.financeservice.settings.piggybank.model.PiggyBankSettings;
import com.finovara.financeservice.util.transaction.piggybank.manager.PiggyBankManagerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RoundUpWriterTest {

    private static final Long USER_ID = 1L;
    private static final Long PIGGY_BANK_ID = 2L;

    @Mock
    private PiggyBankManagerService piggyBankManagerService;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private RoundUpWriter roundUpWriter;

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
        void shouldEnableRoundUpAndQueueEnabledActivityWhenEnabled() {
            roundUpWriter.save(USER_ID, PIGGY_BANK_ID, true);

            assertTrue(piggyBank.getSettings().isRoundUpActive());
            assertEventStatus(SettingActivityStatus.ENABLED);
        }

        @Test
        void shouldDisableRoundUpAndQueueDisabledActivityWhenDisabled() {
            roundUpWriter.save(USER_ID, PIGGY_BANK_ID, false);

            assertFalse(piggyBank.getSettings().isRoundUpActive());
            assertEventStatus(SettingActivityStatus.DISABLED);
        }

        private void assertEventStatus(SettingActivityStatus expectedStatus) {
            ArgumentCaptor<SettingsActivityEvent> eventCaptor = ArgumentCaptor.forClass(SettingsActivityEvent.class);
            verify(outboxService).save(eq("PiggyBank"), eq(PIGGY_BANK_ID.toString()), eq("settings.changed"),
                    eventCaptor.capture());
            assertEquals(expectedStatus, eventCaptor.getValue().status());
        }
    }
}

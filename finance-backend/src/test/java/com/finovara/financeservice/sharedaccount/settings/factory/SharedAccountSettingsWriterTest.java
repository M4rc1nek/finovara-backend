package com.finovara.financeservice.sharedaccount.settings.factory;

import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettings;
import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettingsRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SharedAccountSettingsWriterTest {

    private static final Long OWNER_ID = 1L;
    private static final Long MEMBER_ID = 2L;

    @Mock
    private SharedAccountSettingsRepository sharedAccountSettingsRepository;

    @Captor
    private ArgumentCaptor<SharedAccountSettings> settingsCaptor;

    @InjectMocks
    private SharedAccountSettingsWriter writer;

    @Nested
    class CreateDefault {

        @Test
        void shouldSaveDisabledDefaultsWhenCreatingSharedAccountSettings() {
            writer.createDefault(OWNER_ID, MEMBER_ID);

            verify(sharedAccountSettingsRepository).save(settingsCaptor.capture());
            SharedAccountSettings settings = settingsCaptor.getValue();
            assertFalse(settings.isSpendControlEnabled());
            assertEquals(BigDecimal.ZERO, settings.getSpendControlPercentage());
            assertFalse(settings.isExpenseAnalysisEnabled());
            assertFalse(settings.isLargeExpenseNotificationEnabled());
            assertEquals(BigDecimal.ZERO, settings.getLargeExpenseNotificationThreshold());
            assertFalse(settings.isPiggyBankGoalAchievedNotificationEnabled());
            assertEquals(OWNER_ID, settings.getOwnerId());
            assertEquals(MEMBER_ID, settings.getMemberId());
        }
    }
}

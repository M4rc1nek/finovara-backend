package com.finovara.financeservice.util.settings.recurring;

import com.finovara.financeservice.settings.finances.recurring.model.RecurringSettings;
import com.finovara.financeservice.settings.finances.recurring.repository.RecurringSettingsRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecurringSettingsManagerTest {

    private static final Long USER_ID = 10L;
    private static final Long PIGGY_BANK_ID = 20L;
    private static final List<Long> PIGGY_BANK_IDS = List.of(PIGGY_BANK_ID);

    @Mock
    private RecurringSettingsRepository recurringSettingsRepository;

    @Mock
    private RecurringSettings settings;

    @InjectMocks
    private RecurringSettingsManager manager;

    @Nested
    class GetByUserIdAndPiggyBankIdForUpdate {

        @Test
        void shouldReturnSettingsWhenMatchingSettingsExist() {
            when(recurringSettingsRepository.findByUserIdAndPiggyBankIdForUpdate(USER_ID, PIGGY_BANK_ID))
                    .thenReturn(Optional.of(settings));

            Optional<RecurringSettings> result = manager.findByUserIdAndPiggyBankIdForUpdate(USER_ID, PIGGY_BANK_ID);

            assertSame(settings, result.orElseThrow());
            verify(recurringSettingsRepository).findByUserIdAndPiggyBankIdForUpdate(USER_ID, PIGGY_BANK_ID);
        }

        @Test
        void shouldReturnEmptyWhenMatchingSettingsDoNotExist() {
            when(recurringSettingsRepository.findByUserIdAndPiggyBankIdForUpdate(USER_ID, PIGGY_BANK_ID))
                    .thenReturn(Optional.empty());

            Optional<RecurringSettings> result = manager.findByUserIdAndPiggyBankIdForUpdate(USER_ID, PIGGY_BANK_ID);

            assertTrue(result.isEmpty());
            verify(recurringSettingsRepository).findByUserIdAndPiggyBankIdForUpdate(USER_ID, PIGGY_BANK_ID);
        }
    }

    @Nested
    class GetAllByPiggyBankIds {

        @Test
        void shouldReturnSettingsWhenPiggyBankIdsAreProvided() {
            when(recurringSettingsRepository.findAllByPiggyBankIdIn(PIGGY_BANK_IDS)).thenReturn(List.of(settings));

            List<RecurringSettings> result = manager.getAllByPiggyBankIds(PIGGY_BANK_IDS);

            assertSame(settings, result.get(0));
            verify(recurringSettingsRepository).findAllByPiggyBankIdIn(PIGGY_BANK_IDS);
        }
    }

}

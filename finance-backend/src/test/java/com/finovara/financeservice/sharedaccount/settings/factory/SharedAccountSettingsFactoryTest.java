package com.finovara.financeservice.sharedaccount.settings.factory;

import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettings;
import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettingsRepository;
import com.finovara.financeservice.util.sharedaccount.settings.SharedSettingsManager;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SharedAccountSettingsFactoryTest {

    private static final Long OWNER_ID = 1L;
    private static final Long MEMBER_ID = 2L;

    @Mock
    private SharedAccountSettingsRepository sharedAccountSettingsRepository;

    @Mock
    private SharedSettingsManager sharedSettingsManager;

    @Mock
    private SharedAccountSettingsWriter sharedAccountSettingsWriter;

    @InjectMocks
    private SharedAccountSettingsFactory factory;

    @Nested
    class CreateDefaultSettings {

        @Test
        void shouldDelegateCreationWhenSettingsDoNotYetExist() {
            factory.createDefaultSharedAccountSettingsIfNotExist(OWNER_ID, MEMBER_ID);

            verify(sharedAccountSettingsWriter).createDefault(OWNER_ID, MEMBER_ID);
        }

        @Test
        void shouldIgnoreUniqueConflictWhenSettingsAlreadyExist() {
            DataIntegrityViolationException exception = new DataIntegrityViolationException("duplicate");
            doThrow(exception).when(sharedAccountSettingsWriter).createDefault(OWNER_ID, MEMBER_ID);
            when(sharedSettingsManager.getAllByOwnerIdAndMemberId(OWNER_ID, MEMBER_ID))
                    .thenReturn(List.of(SharedAccountSettings.builder().ownerId(OWNER_ID).memberId(MEMBER_ID).build()));

            factory.createDefaultSharedAccountSettingsIfNotExist(OWNER_ID, MEMBER_ID);
        }

        @Test
        void shouldRethrowIntegrityFailureWhenMatchingSettingsAreAbsent() {
            DataIntegrityViolationException exception = new DataIntegrityViolationException("constraint");
            doThrow(exception).when(sharedAccountSettingsWriter).createDefault(OWNER_ID, MEMBER_ID);
            when(sharedSettingsManager.getAllByOwnerIdAndMemberId(OWNER_ID, MEMBER_ID))
                    .thenReturn(List.of());

            assertThrows(DataIntegrityViolationException.class,
                    () -> factory.createDefaultSharedAccountSettingsIfNotExist(OWNER_ID, MEMBER_ID));
        }
    }
}

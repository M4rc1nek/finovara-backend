package com.finovara.securitymonitoring.util.accountchange;

import com.finovara.securitymonitoring.accountchange.model.AccountChangeProfile;
import com.finovara.securitymonitoring.accountchange.repository.AccountChangeProfileRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountChangeProfileManagerTest {

    private static final Long USER_ID = 10L;

    @Mock
    private AccountChangeProfileRepository accountChangeProfileRepository;

    @Mock
    private AccountChangeProfile profile;

    @InjectMocks
    private AccountChangeProfileManager manager;

    @Nested
    class FindByUserId {

        @Test
        void shouldReturnProfileWhenUserIdExists() {
            when(accountChangeProfileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));

            Optional<AccountChangeProfile> result = manager.findByUserId(USER_ID);

            assertSame(profile, result.orElseThrow());
            verify(accountChangeProfileRepository).findByUserId(USER_ID);
        }

        @Test
        void shouldReturnEmptyWhenUserIdHasNoProfile() {
            when(accountChangeProfileRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

            Optional<AccountChangeProfile> result = manager.findByUserId(USER_ID);

            assertTrue(result.isEmpty());
            verify(accountChangeProfileRepository).findByUserId(USER_ID);
        }
    }
}

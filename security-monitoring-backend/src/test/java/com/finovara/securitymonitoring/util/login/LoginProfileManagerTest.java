package com.finovara.securitymonitoring.util.login;

import com.finovara.securitymonitoring.login.model.LoginProfile;
import com.finovara.securitymonitoring.login.repository.LoginProfileRepository;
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
class LoginProfileManagerTest {

    private static final Long USER_ID = 10L;

    @Mock
    private LoginProfileRepository loginProfileRepository;

    @Mock
    private LoginProfile profile;

    @InjectMocks
    private LoginProfileManager manager;

    @Nested
    class GetByUserId {

        @Test
        void shouldReturnProfileWhenUserIdExists() {
            when(loginProfileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));

            Optional<LoginProfile> result = manager.findByUserId(USER_ID);

            assertSame(profile, result.orElseThrow());
            verify(loginProfileRepository).findByUserId(USER_ID);
        }

        @Test
        void shouldReturnEmptyWhenProfileDoesNotExist() {
            when(loginProfileRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

            Optional<LoginProfile> result = manager.findByUserId(USER_ID);

            assertTrue(result.isEmpty());
            verify(loginProfileRepository).findByUserId(USER_ID);
        }
    }
}

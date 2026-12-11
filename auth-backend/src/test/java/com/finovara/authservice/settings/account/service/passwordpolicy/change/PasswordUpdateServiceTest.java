package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordUpdateServiceTest {

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private PasswordUpdateWriter writer;

    @InjectMocks
    private PasswordUpdateService service;

    @Nested
    class UpdatePassword {

        @Test
        void shouldPreparePasswordAndActivityBeforeDelegatingWriteWhenUpdatingPassword() {
            Long userId = 1L;
            MockHttpServletRequest request = new MockHttpServletRequest();
            request.setRemoteAddr("127.0.0.1");
            request.addHeader("User-Agent", "Chrome/120.0");
            when(passwordEncoder.encode("newPassword")).thenReturn("encodedPassword");

            service.updatePassword(userId, "newPassword", request);

            ArgumentCaptor<PreparedPasswordUpdate> update = ArgumentCaptor.forClass(PreparedPasswordUpdate.class);
            verify(writer).update(update.capture());
            assertEquals(userId, update.getValue().userId());
            assertEquals("encodedPassword", update.getValue().encodedPassword());
            assertEquals(AccountChangeActivityType.PASSWORD_CHANGED, update.getValue().activity().type());
            assertEquals("127.0.0.1", update.getValue().activity().ipAddress());
            assertEquals("Localhost", update.getValue().activity().location());
        }
    }
}

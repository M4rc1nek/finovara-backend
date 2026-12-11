package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordUpdateWriterTest {

    @Mock
    private UserManagerService userManagerService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxService outboxService;

    @Mock
    private User user;

    @InjectMocks
    private PasswordUpdateWriter passwordUpdateWriter;

    @Nested
    class Update {

        @Test
        void shouldUpdatePasswordAndSaveNotificationsAtomicallyWhenPreparedUpdateIsValid() {
            PreparedPasswordUpdate update = new PreparedPasswordUpdate(1L, "encoded-password", null);
            when(userManagerService.getUserByIdForUpdateOrThrow(1L)).thenReturn(user);
            when(user.getUsername()).thenReturn("anna");
            when(user.getEmail()).thenReturn("anna@example.com");

            passwordUpdateWriter.update(update);

            verify(user).setPassword("encoded-password");
            verify(userRepository).save(user);
            verify(outboxService).save(eq("User"), eq("1"), eq("account.changed"), eq(null));
            verify(outboxService).save(eq("User"), eq("1"), eq("notification.email.send"), any());
        }

        @Test
        void shouldNotSaveNotificationsWhenUserLookupFails() {
            PreparedPasswordUpdate update = new PreparedPasswordUpdate(1L, "encoded-password", null);
            doThrow(new IllegalStateException()).when(userManagerService).getUserByIdForUpdateOrThrow(1L);

            assertThrows(IllegalStateException.class, () -> passwordUpdateWriter.update(update));

            verifyNoInteractions(userRepository, outboxService);
        }

        @Test
        void shouldNotSaveNotificationsWhenUserSaveFails() {
            PreparedPasswordUpdate update = new PreparedPasswordUpdate(1L, "encoded-password", null);
            when(userManagerService.getUserByIdForUpdateOrThrow(1L)).thenReturn(user);
            doThrow(new IllegalStateException()).when(userRepository).save(user);

            assertThrows(IllegalStateException.class, () -> passwordUpdateWriter.update(update));

            verifyNoInteractions(outboxService);
        }
    }
}

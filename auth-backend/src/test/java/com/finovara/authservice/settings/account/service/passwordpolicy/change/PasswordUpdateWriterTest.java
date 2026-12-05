package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PasswordUpdateWriterTest {

    @Test
    void shouldUpdatePasswordAndSaveNotificationsAtomically() {
        UserManagerService userManager = mock(UserManagerService.class);
        UserRepository userRepository = mock(UserRepository.class);
        OutboxService outboxService = mock(OutboxService.class);
        User user = mock(User.class);
        when(userManager.getUserByIdForUpdateOrThrow(1L)).thenReturn(user);
        when(user.getUsername()).thenReturn("anna");
        when(user.getEmail()).thenReturn("anna@example.com");
        PasswordUpdateWriter writer = new PasswordUpdateWriter(userManager, userRepository, outboxService);
        PreparedPasswordUpdate update = new PreparedPasswordUpdate(1L, "encoded-password", null);

        writer.update(update);

        verify(user).setPassword("encoded-password");
        verify(userRepository).save(user);
        verify(outboxService).save(eq("User"), eq("1"), eq("account.changed"), eq(null));
        verify(outboxService).save(eq("User"), eq("1"), eq("notification.email.send"), any());
    }
}

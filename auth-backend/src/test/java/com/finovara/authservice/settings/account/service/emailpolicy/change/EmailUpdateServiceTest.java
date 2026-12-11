package com.finovara.authservice.settings.account.service.emailpolicy.change;

import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.util.notification.event.SendEmailEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailUpdateServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxService outboxService;

    private AccountChangeActivityEvent activity;

    @InjectMocks
    private EmailUpdateService emailUpdateService;

    private User user;

    private static final Long USER_ID = 1L;
    private static final String USERNAME = "jankowalski";
    private static final String OLD_EMAIL = "old@example.com";
    private static final String NEW_EMAIL = "new@example.com";

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(USER_ID);
        user.setUsername(USERNAME);
        user.setEmail(OLD_EMAIL);
        activity = new AccountChangeActivityEvent(USER_ID, AccountChangeActivityType.EMAIL_CHANGED,
                "Chrome", "127.0.0.1", "Test", LocalDateTime.now());

        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Nested
    class UpdateEmail {

        @Test
        void shouldUpdateUserEmailAndPersistWhenEmailChangeIsConfirmed() {
            emailUpdateService.updateEmail(user, NEW_EMAIL, activity);

            assertThat(user.getEmail()).isEqualTo(NEW_EMAIL);
            verify(userRepository).save(user);
        }

        @Test
        void shouldSaveEmailNotificationToOutboxWhenEmailIsUpdated() {
            emailUpdateService.updateEmail(user, NEW_EMAIL, activity);

            ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
            verify(outboxService).save(
                    eq("User"),
                    eq(USER_ID.toString()),
                    eq("notification.email.send"),
                    payloadCaptor.capture()
            );

            SendEmailEvent event = (SendEmailEvent) payloadCaptor.getValue();
            assertThat(event.userId()).isEqualTo(USER_ID);
            assertThat(event.username()).isEqualTo(USERNAME);
            assertThat(event.email()).isEqualTo(NEW_EMAIL);
        }

        @Test
        void shouldSaveActivityEventToOutboxWhenEmailIsUpdated() {
            emailUpdateService.updateEmail(user, NEW_EMAIL, activity);

            ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
            verify(outboxService).save(
                    eq("User"),
                    eq(USER_ID.toString()),
                    eq("account.changed"),
                    payloadCaptor.capture()
            );

            AccountChangeActivityEvent event = (AccountChangeActivityEvent) payloadCaptor.getValue();
            assertThat(event.userId()).isEqualTo(USER_ID);
            assertThat(event.type()).isEqualTo(AccountChangeActivityType.EMAIL_CHANGED);
            assertThat(event.occurredAt()).isNotNull();
        }

        @Test
        void shouldSaveBothOutboxEventsExactlyOnceWhenEmailIsUpdated() {
            emailUpdateService.updateEmail(user, NEW_EMAIL, activity);

            verify(outboxService, times(2)).save(any(), any(), any(), any());
        }
    }
}

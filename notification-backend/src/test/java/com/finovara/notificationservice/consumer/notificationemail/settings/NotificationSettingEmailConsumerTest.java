package com.finovara.notificationservice.consumer.notificationemail.settings;

import com.finovara.contracts.util.notification.ActionEmailEventType;
import com.finovara.contracts.util.notification.event.SendEmailEvent;
import com.finovara.contracts.user.event.account.UserCreatedEvent;
import com.finovara.contracts.user.event.account.UserAccountDeletedEvent;
import com.finovara.notificationservice.notificationemail.model.ActionEmailNotificationType;
import com.finovara.notificationservice.notificationemail.model.NotificationEmailSettings;
import com.finovara.notificationservice.util.notificationemail.NotificationEmailSettingsManager;
import com.finovara.notificationservice.notificationemail.util.EmailNotifier;
import com.finovara.notificationservice.notificationemail.settings.NotificationEmailSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationSettingEmailConsumerTest {

    private static final Long USER_ID = 10L;
    private static final String RECIPIENT_EMAIL = "user@example.com";
    private static final String USERNAME = "john";

    @Mock
    private NotificationEmailSettingsManager notificationEmailSettingsManager;

    @Mock
    private NotificationEmailSettingsService notificationEmailSettingsService;

    @Mock
    private EmailNotifier emailNotifier;

    @Mock
    private NotificationEmailSettings settings;

    @Mock
    private SendEmailEvent sendEmailEvent;

    @Mock
    private UserCreatedEvent userCreatedEvent;

    @Mock
    private UserAccountDeletedEvent userAccountDeletedEvent;

    @InjectMocks
    private NotificationSettingEmailConsumer consumer;

    @Nested
    class HandleUserCreated {

        @Test
        void shouldCreateSettingsWhenUserCreatedEventReceived() {
            when(userCreatedEvent.userId()).thenReturn(USER_ID);

            consumer.handleUserCreated(userCreatedEvent);

            verify(notificationEmailSettingsService).createSettingsIfNotExist(USER_ID);
        }
    }

    @Nested
    class SendEmail {

        @BeforeEach
        void setUp() {
            when(sendEmailEvent.userId()).thenReturn(USER_ID);
        }

        @Test
        void shouldSendEmailWhenEmailChangedNotificationEnabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.EMAIL_CHANGED);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());
            when(settings.isNotifyOnEmailChange()).thenReturn(true);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(eq(ActionEmailNotificationType.EMAIL_CHANGED), eq(RECIPIENT_EMAIL), any());
        }

        @Test
        void shouldNotSendEmailWhenEmailChangedNotificationDisabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.EMAIL_CHANGED);
            when(settings.isNotifyOnEmailChange()).thenReturn(false);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier, never()).send(any(), any(), any());
        }

        @Test
        void shouldSendEmailWhenPasswordChangedNotificationEnabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.PASSWORD_CHANGED);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());
            when(settings.isNotifyOnPasswordChange()).thenReturn(true);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(eq(ActionEmailNotificationType.PASSWORD_CHANGED), eq(RECIPIENT_EMAIL), any());
        }

        @Test
        void shouldNotSendEmailWhenPasswordChangedNotificationDisabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.PASSWORD_CHANGED);
            when(settings.isNotifyOnPasswordChange()).thenReturn(false);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier, never()).send(any(), any(), any());
        }

        @Test
        void shouldSendEmailWhenUsernameChangedNotificationEnabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.USERNAME_CHANGED);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());
            when(settings.isNotifyOnUsernameChange()).thenReturn(true);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(eq(ActionEmailNotificationType.USERNAME_CHANGED), eq(RECIPIENT_EMAIL), any());
        }

        @Test
        void shouldNotSendEmailWhenUsernameChangedNotificationDisabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.USERNAME_CHANGED);
            when(settings.isNotifyOnUsernameChange()).thenReturn(false);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier, never()).send(any(), any(), any());
        }

        @Test
        void shouldSendEmailWhenAccountDeletedNotificationEnabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.ACCOUNT_DELETED);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());
            when(settings.isNotifyOnAccountDeleted()).thenReturn(true);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(eq(ActionEmailNotificationType.ACCOUNT_DELETED), eq(RECIPIENT_EMAIL), any());
        }

        @Test
        void shouldNotSendEmailWhenAccountDeletedNotificationDisabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.ACCOUNT_DELETED);
            when(settings.isNotifyOnAccountDeleted()).thenReturn(false);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier, never()).send(any(), any(), any());
        }

        @Test
        void shouldSendEmailWhenWalletLowBalanceNotificationEnabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.WALLET_LOW_BALANCE);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());
            when(settings.isNotifyOnWalletLowBalance()).thenReturn(true);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(eq(ActionEmailNotificationType.WALLET_LOW_BALANCE), eq(RECIPIENT_EMAIL), any());
        }

        @Test
        void shouldNotSendEmailWhenWalletLowBalanceNotificationDisabled() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.WALLET_LOW_BALANCE);
            when(settings.isNotifyOnWalletLowBalance()).thenReturn(false);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier, never()).send(any(), any(), any());
        }

        @Test
        void shouldAlwaysSendEmailWhenLargeExpenseDetectedRegardlessOfSettings() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.SHARED_ACCOUNT_LARGE_EXPENSE_DETECTED);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(eq(ActionEmailNotificationType.SHARED_ACCOUNT_LARGE_EXPENSE_DETECTED), eq(RECIPIENT_EMAIL), any());
        }

        @Test
        void shouldAlwaysSendEmailWhenPiggyBankGoalAchievedRegardlessOfSettings() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.SHARED_ACCOUNT_PIGGY_BANK_GOAL_ACHIEVED);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(eq(ActionEmailNotificationType.SHARED_ACCOUNT_PIGGY_BANK_GOAL_ACHIEVED), eq(RECIPIENT_EMAIL), any());
        }

        @Test
        void shouldNotSendEmailWhenSettingsNotFoundForUser() {
            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier, never()).send(any(), any(), any());
        }

        @Test
        void shouldMergeUsernameAndEmailIntoPlaceholdersWhenAbsent() {
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.EMAIL_CHANGED);
            when(sendEmailEvent.placeholders()).thenReturn(new HashMap<>());
            when(settings.isNotifyOnEmailChange()).thenReturn(true);

            ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(any(), eq(RECIPIENT_EMAIL), captor.capture());
            assertEquals(USERNAME, captor.getValue().get("username"));
            assertEquals(RECIPIENT_EMAIL, captor.getValue().get("email"));
        }

        @Test
        void shouldNotOverrideExistingPlaceholdersWithDefaults() {
            Map<String, String> existingPlaceholders = new HashMap<>();
            existingPlaceholders.put("username", "custom-username");
            existingPlaceholders.put("email", "custom@example.com");
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));
            when(sendEmailEvent.email()).thenReturn(RECIPIENT_EMAIL);
            when(sendEmailEvent.username()).thenReturn(USERNAME);
            when(sendEmailEvent.eventType()).thenReturn(ActionEmailEventType.EMAIL_CHANGED);
            when(sendEmailEvent.placeholders()).thenReturn(existingPlaceholders);
            when(settings.isNotifyOnEmailChange()).thenReturn(true);

            ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);

            consumer.sendEmail(sendEmailEvent);

            verify(emailNotifier).send(any(), eq(RECIPIENT_EMAIL), captor.capture());
            assertEquals("custom-username", captor.getValue().get("username"));
            assertEquals("custom@example.com", captor.getValue().get("email"));
            assertEquals(Map.of("username", "custom-username", "email", "custom@example.com"), existingPlaceholders);
        }
    }

    @Nested
    class DeleteSettings {

        @Test
        void shouldDeleteSettingsWhenSettingsExistForUser() {
            when(userAccountDeletedEvent.userId()).thenReturn(USER_ID);
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(settings));

            consumer.deleteSettings(userAccountDeletedEvent);

            verify(notificationEmailSettingsService).deleteSettings(settings);
        }

        @Test
        void shouldNotDeleteSettingsWhenSettingsNotFoundForUser() {
            when(userAccountDeletedEvent.userId()).thenReturn(USER_ID);
            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.empty());

            consumer.deleteSettings(userAccountDeletedEvent);

            verify(notificationEmailSettingsService, never()).deleteSettings(any());
        }
    }
}
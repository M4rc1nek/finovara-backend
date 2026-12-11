package com.finovara.notificationservice.notificationemail.settings.action.usernamechange.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.mainaccount.activity.event.settings.SettingsActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SettingActivityStatus;
import com.finovara.contracts.mainaccount.activity.model.SettingType;
import com.finovara.notificationservice.feignclient.AuthBackendClient;
import com.finovara.notificationservice.notificationemail.dto.NotificationEmailDto;
import com.finovara.notificationservice.notificationemail.model.NotificationEmailSettings;
import com.finovara.notificationservice.notificationemail.settings.repository.NotificationEmailSettingsRepository;
import com.finovara.notificationservice.util.notificationemail.NotificationEmailSettingsManager;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotifyUsernameChangeServiceActionTest {

    private static final Long USER_ID = 1L;
    private static final String AUTH_CODE = "AUTH123";

    @Mock
    private NotificationEmailSettingsRepository notificationEmailSettingsRepository;

    @Mock
    private NotificationEmailSettingsManager notificationEmailSettingsManager;

    @Mock
    private AuthBackendClient authBackendClient;

    @Mock
    private OutboxService outboxService;

    @Mock
    private AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Mock
    private NotificationEmailSettings notificationEmailSettings;

    @InjectMocks
    private NotifyUsernameChangeServiceAction action;

    @Nested
    class ApplySetting {

        @Test
        void shouldSetNotifyOnUsernameChangeToTrue() {
            NotificationEmailDto dto = new NotificationEmailDto(true, null);

            action.applySetting(notificationEmailSettings, dto);

            verify(notificationEmailSettings).setNotifyOnUsernameChange(true);
        }

        @Test
        void shouldSetNotifyOnUsernameChangeToFalse() {
            NotificationEmailDto dto = new NotificationEmailDto(false, null);

            action.applySetting(notificationEmailSettings, dto);

            verify(notificationEmailSettings).setNotifyOnUsernameChange(false);
        }
    }

    @Nested
    class MapToDto {

        @Test
        void shouldMapEnabledTrueFromSettings() {
            when(notificationEmailSettings.isNotifyOnUsernameChange()).thenReturn(true);

            NotificationEmailDto dto = action.mapToDto(notificationEmailSettings);

            assertTrue(dto.enabled());
        }

        @Test
        void shouldMapEnabledFalseFromSettings() {
            when(notificationEmailSettings.isNotifyOnUsernameChange()).thenReturn(false);

            NotificationEmailDto dto = action.mapToDto(notificationEmailSettings);

            assertFalse(dto.enabled());
        }
    }

    @Nested
    class HandleActivity {

        @Test
        void shouldSendEnabledActivityEventToKafka() {
            action.handleActivity(USER_ID, true);

            ArgumentCaptor<SettingsActivityEvent> eventCaptor = ArgumentCaptor.forClass(SettingsActivityEvent.class);
            verify(outboxService).save(eq("NotificationSettings"), eq(USER_ID.toString()), eq("settings.changed"), eventCaptor.capture());
            SettingsActivityEvent event = eventCaptor.getValue();
            assertEquals(USER_ID, event.userId());
            assertEquals(SettingType.NOTIFICATION_USERNAME_CHANGED, event.settingType());
            assertEquals(SettingActivityStatus.ENABLED, event.status());
        }

        @Test
        void shouldSendDisabledActivityEventToKafka() {
            action.handleActivity(USER_ID, false);

            ArgumentCaptor<SettingsActivityEvent> eventCaptor = ArgumentCaptor.forClass(SettingsActivityEvent.class);
            verify(outboxService).save(eq("NotificationSettings"), eq(USER_ID.toString()), eq("settings.changed"), eventCaptor.capture());
            SettingsActivityEvent event = eventCaptor.getValue();
            assertEquals(USER_ID, event.userId());
            assertEquals(SettingType.NOTIFICATION_USERNAME_CHANGED, event.settingType());
            assertEquals(SettingActivityStatus.DISABLED, event.status());
        }
    }

    @Nested
    class SaveEmailNotification {

        @Test
        void shouldApplySettingAndTriggerKafkaEventWhenSaving() {
            NotificationEmailDto dto = new NotificationEmailDto(true, AUTH_CODE);

            when(notificationEmailSettingsManager.findByUserId(USER_ID)).thenReturn(Optional.of(notificationEmailSettings));

            action.saveEmailNotification(USER_ID, dto);

            verify(notificationEmailSettings).setNotifyOnUsernameChange(true);
            verify(notificationEmailSettingsRepository).save(notificationEmailSettings);
            verify(outboxService).save(eq("NotificationSettings"), eq(USER_ID.toString()), eq("settings.changed"), any());
        }
    }
}

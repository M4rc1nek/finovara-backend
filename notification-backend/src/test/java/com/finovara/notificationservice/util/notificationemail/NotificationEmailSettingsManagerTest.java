package com.finovara.notificationservice.util.notificationemail;

import com.finovara.notificationservice.notificationemail.model.NotificationEmailSettings;
import com.finovara.notificationservice.notificationemail.settings.repository.NotificationEmailSettingsRepository;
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
class NotificationEmailSettingsManagerTest {

    private static final Long USER_ID = 10L;

    @Mock
    private NotificationEmailSettings settings;

    @Mock
    private NotificationEmailSettingsRepository notificationEmailSettingsRepository;

    @InjectMocks
    private NotificationEmailSettingsManager manager;

    @Nested
    class FindByUserId {

        @Test
        void shouldReturnSettingsWhenUserIdExists() {
            when(notificationEmailSettingsRepository.findByUserId(USER_ID)).thenReturn(Optional.of(settings));

            Optional<NotificationEmailSettings> result = manager.findByUserId(USER_ID);

            assertSame(settings, result.orElseThrow());
            verify(notificationEmailSettingsRepository).findByUserId(USER_ID);
        }

        @Test
        void shouldReturnEmptyWhenSettingsDoNotExist() {
            when(notificationEmailSettingsRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

            Optional<NotificationEmailSettings> result = manager.findByUserId(USER_ID);

            assertTrue(result.isEmpty());
            verify(notificationEmailSettingsRepository).findByUserId(USER_ID);
        }
    }
}

package com.finovara.notificationservice.util.notificationemail;

import com.finovara.notificationservice.notificationemail.model.NotificationEmailSettings;
import com.finovara.notificationservice.notificationemail.settings.repository.NotificationEmailSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class NotificationEmailSettingsManager {
    private final NotificationEmailSettingsRepository notificationEmailSettingsRepository;

    public Optional<NotificationEmailSettings> findByUserId(Long userId) {
        return notificationEmailSettingsRepository.findByUserId(userId);
    }

}

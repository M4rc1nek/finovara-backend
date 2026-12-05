package com.finovara.authservice.settings.account.service;

import com.finovara.authservice.settings.account.dto.AccountSettingsDto;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.notification.ActionEmailEventType;
import com.finovara.contracts.util.notification.event.SendEmailEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AccountWriter {

    private final UserRepository userRepository;
    private final UserManagerService userManagerService;
    private final OutboxService outboxService;

    @Transactional
    public AccountSettingsDto changeUsername(AccountSettingsDto accountSettingsDto, Long userId, String newUsername,
                                             AccountChangeActivityEvent activity) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);

        user.setUsername(newUsername);
        userRepository.save(user);

        outboxService.save("User", userId.toString(), "account.changed", activity);
        outboxService.save("User", userId.toString(), "notification.email.send",
                new SendEmailEvent(user.getId(), user.getUsername(), user.getEmail(),
                        ActionEmailEventType.USERNAME_CHANGED, Map.of()));

        return accountSettingsDto;
    }
}

package com.finovara.authservice.settings.account.service.passwordpolicy.change;

import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.notification.ActionEmailEventType;
import com.finovara.contracts.util.notification.event.SendEmailEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class PasswordUpdateWriter {

    private final UserManagerService userManagerService;
    private final UserRepository userRepository;
    private final OutboxService outboxService;

    @Transactional
    public void update(PreparedPasswordUpdate update) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(update.userId());
        user.setPassword(update.encodedPassword());
        userRepository.save(user);

        outboxService.save("User", update.userId().toString(), "account.changed", update.activity());
        outboxService.save("User", update.userId().toString(), "notification.email.send", new SendEmailEvent(update.userId(), user.getUsername(), user.getEmail(), ActionEmailEventType.PASSWORD_CHANGED, Map.of()));
    }
}

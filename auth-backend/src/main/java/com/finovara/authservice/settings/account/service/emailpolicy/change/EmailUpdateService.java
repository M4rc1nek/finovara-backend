package com.finovara.authservice.settings.account.service.emailpolicy.change;

import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.util.notification.ActionEmailEventType;
import com.finovara.contracts.util.notification.event.SendEmailEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EmailUpdateService {

    private final UserRepository userRepository;
    private final OutboxService outboxService;

    public void updateEmail(User user, String email, AccountChangeActivityEvent activity) {
        user.setEmail(email);
        userRepository.save(user);

        outboxService.save("User", user.getId().toString(), "account.changed", activity);
        outboxService.save("User", user.getId().toString(), "notification.email.send",
                new SendEmailEvent(user.getId(), user.getUsername(), user.getEmail(),
                        ActionEmailEventType.EMAIL_CHANGED, Map.of()));
    }
}

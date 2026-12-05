package com.finovara.authservice.user.service;

import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.event.account.UserCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserRegistrationWriter {

    private final UserRepository userRepository;
    private final OutboxService outboxService;

    @Transactional
    public User createUser(User user) {
        User savedUser = userRepository.save(user);
        outboxService.save("User", savedUser.getId().toString(), "user.created",
                new UserCreatedEvent(savedUser.getId(), savedUser.getUsername(), savedUser.getEmail(), savedUser.getCreatedAt()));
        return savedUser;
    }
}

package com.finovara.authservice.security.oauth2.password;

import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OAuth2PasswordWriter {

    private final UserManagerService userManagerService;
    private final UserRepository userRepository;

    @Transactional
    public void createPassword(Long userId, String encodedPassword) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);
        user.setPassword(encodedPassword);
        user.setPasswordSet(true);
        userRepository.save(user);
    }
}

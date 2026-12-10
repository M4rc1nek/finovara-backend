package com.finovara.securitymonitoring.util.login;

import com.finovara.securitymonitoring.login.model.LoginProfile;
import com.finovara.securitymonitoring.login.repository.LoginProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class LoginProfileManager {
    private final LoginProfileRepository loginProfileRepository;

    public Optional<LoginProfile> findByUserId(Long userId) {
        return loginProfileRepository.findByUserId(userId);
    }
}

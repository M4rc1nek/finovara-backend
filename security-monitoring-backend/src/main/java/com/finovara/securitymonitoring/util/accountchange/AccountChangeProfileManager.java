package com.finovara.securitymonitoring.util.accountchange;

import com.finovara.securitymonitoring.accountchange.model.AccountChangeProfile;
import com.finovara.securitymonitoring.accountchange.repository.AccountChangeProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class AccountChangeProfileManager {
    private final AccountChangeProfileRepository accountChangeProfileRepository;

    public Optional<AccountChangeProfile> findByUserId(Long userId) {
        return accountChangeProfileRepository.findByUserId(userId);
    }
}

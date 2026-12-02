package com.finovara.authservice.settings.account.service;

import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.settings.account.dto.AccountSettingsDto;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import com.finovara.contracts.util.notification.ActionEmailEventType;
import com.finovara.contracts.util.notification.event.SendEmailEvent;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class AccountWriter {

    private final UserRepository userRepository;
    private final UserManagerService userManagerService;
    private final OutboxService outboxService;
    private final RiskGuardService riskGuardService;

    @Transactional
    public AccountSettingsDto changeUsername(AccountSettingsDto accountSettingsDto, Long userId, HttpServletRequest request) {
        User user = userManagerService.getUserByIdForUpdateOrThrow(userId);
        String newUsername = accountSettingsDto.username();

        if (!newUsername.equals(user.getUsername()) && userRepository.existsByUsername(newUsername)) {
            throw new EntityAlreadyExistsException("Username is already taken");
        }

        riskGuardService.guard(userId, RiskTriggerType.USERNAME_CHANGED, user.getEmail(), accountSettingsDto.riskVerificationSourceEventId(), request);

        user.setUsername(newUsername);
        userRepository.save(user);

        String ipAddress = getClientIpAddress(request);
        outboxService.save("User", userId.toString(), "account.changed",
                new AccountChangeActivityEvent(userId, AccountChangeActivityType.USERNAME_CHANGED, getBrowser(request), ipAddress, getLocationFromIp(ipAddress), LocalDateTime.now()));
        outboxService.save("User", userId.toString(), "notification.email.send",
                new SendEmailEvent(user.getId(), user.getUsername(), user.getEmail(),
                        ActionEmailEventType.USERNAME_CHANGED, Map.of()));

        return accountSettingsDto;
    }
}

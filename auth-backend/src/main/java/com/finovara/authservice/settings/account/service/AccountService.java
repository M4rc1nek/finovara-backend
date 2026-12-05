package com.finovara.authservice.settings.account.service;

import com.finovara.authservice.settings.account.dto.AccountSettingsDto;
import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final UserManagerService userManagerService;
    private final AccountWriter accountWriter;
    private final UserRepository userRepository;
    private final RiskGuardService riskGuardService;
    private final AdditionalAuthorizationService additionalAuthorizationService;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    public AccountSettingsDto updateUsername(AccountSettingsDto accountSettingsDto, Long userId, HttpServletRequest request) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(accountSettingsDto.authorizationCode()));
        User user = userManagerService.getUserByIdOrThrow(userId);
        String newUsername = accountSettingsDto.username();
        if (!newUsername.equals(user.getUsername()) && userRepository.existsByUsername(newUsername)) {
            throw new EntityAlreadyExistsException("Username is already taken");
        }

        riskGuardService.guard(userId, RiskTriggerType.USERNAME_CHANGED, user.getEmail(),
                accountSettingsDto.riskVerificationSourceEventId(), request);

        String ipAddress = getClientIpAddress(request);
        AccountChangeActivityEvent activity = new AccountChangeActivityEvent(userId,
                AccountChangeActivityType.USERNAME_CHANGED, getBrowser(request), ipAddress,
                getLocationFromIp(ipAddress), LocalDateTime.now());
        try {
            return accountWriter.changeUsername(accountSettingsDto, userId, newUsername, activity);
        } catch (DataIntegrityViolationException exception) {
            throw new EntityAlreadyExistsException("Username is already taken");
        }
    }

    public AccountSettingsDto getAccountSettings(Long userId) {
        User user = userManagerService.getUserByIdOrThrow(userId);
        String profileImageUrl = user.getProfileImageUrl();

        return new AccountSettingsDto(user.getUsername(), user.getEmail(), user.getCreatedAt(), profileImageUrl, null, null);
    }
}
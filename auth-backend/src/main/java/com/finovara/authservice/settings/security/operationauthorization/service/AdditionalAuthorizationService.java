package com.finovara.authservice.settings.security.operationauthorization.service;

import com.finovara.authservice.settings.security.SecuritySettings;
import com.finovara.authservice.util.settings.security.SecuritySettingsManager;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationRequest;
import com.finovara.authservice.settings.security.operationauthorization.dto.AdditionalAuthorizationSettingsResponse;
import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.contracts.exception.forbidden.InvalidPasswordException;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.user.authorization.dto.ConfirmAuthorizationCodeDto;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class AdditionalAuthorizationService {

    private final PasswordEncoder passwordEncoder;
    private final SecuritySettingsManager securitySettingsManager;
    private final PasswordValidator passwordValidator;
    private final AdditionalAuthorizationWriter writer;

    public void saveAdditionalAuthorization(Long userId, AdditionalAuthorizationRequest additionalAuthorizationRequest, HttpServletRequest httpServletRequest) {
        passwordValidator.validatePassword(userId, additionalAuthorizationRequest.confirmPasswordDto());

        if (additionalAuthorizationRequest.additionalAuthorizationEnabled()) {
            return;
        }

        String ipAddress = getClientIpAddress(httpServletRequest);
        AccountChangeActivityEvent activity = new AccountChangeActivityEvent(userId,
                AccountChangeActivityType.ADDITIONAL_AUTHORIZATION_DISABLED, getBrowser(httpServletRequest),
                ipAddress, getLocationFromIp(ipAddress), LocalDateTime.now());
        writer.disable(userId, activity);
    }

    public AdditionalAuthorizationSettingsResponse getAdditionalAuthorizationSettings(Long userId) {
        SecuritySettings securitySettings = securitySettingsManager.getSecuritySettingsByUserId(userId);
        return new AdditionalAuthorizationSettingsResponse(securitySettings.isAdditionalAuthorizationEnabled());
    }

    public void regenerateCode(Long userId, ConfirmPasswordDto confirmPasswordDto) {
        passwordValidator.validatePassword(userId, confirmPasswordDto);

        SecuritySettings securitySettings = securitySettingsManager.getSecuritySettingsByUserId(userId);
        if (!securitySettings.isAdditionalAuthorizationEnabled()) {
            throw new InvalidPasswordException("Additional authorization is not enabled");
        }
    }

    public Boolean visibleAdditionalAuthorization(Long userId) {
        return securitySettingsManager.getSecuritySettingsByUserId(userId).isAdditionalAuthorizationVisible();
    }

    public void confirmAdditionalAuthorizationCode(Long userId, ConfirmAuthorizationCodeDto confirmAuthorizationCodeDto) {
        SecuritySettings securitySettings = securitySettingsManager.getSecuritySettingsByUserId(userId);

        if (!securitySettings.isAdditionalAuthorizationEnabled()) {
            return;
        }

        if (confirmAuthorizationCodeDto == null || confirmAuthorizationCodeDto.code() == null) {
            writer.setVisible(userId, true);
            throw new InvalidPasswordException("Authorization code is required");
        }

        if (!passwordEncoder.matches(confirmAuthorizationCodeDto.code(), securitySettings.getAdditionalAuthorizationCode())) {
            writer.setVisible(userId, true);
            throw new InvalidPasswordException("Incorrect authorization code");
        }
        writer.setVisible(userId, false);
    }
}
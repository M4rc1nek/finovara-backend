package com.finovara.authservice.settings.account.service.profileimage;

import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.mainaccount.activity.event.secure.accountchange.activity.AccountChangeActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.AccountChangeActivityType;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Paths;
import java.time.LocalDateTime;

import static com.finovara.contracts.user.clientdata.browser.UserBrowser.getBrowser;
import static com.finovara.contracts.user.clientdata.ip.ClientIp.getClientIpAddress;
import static com.finovara.contracts.user.clientdata.location.UserLocation.getLocationFromIp;

@Service
@RequiredArgsConstructor
public class ProfileImageUpdateService {

    private final ProfileImageWriter profileImageWriter;
    private final UserManagerService userManagerService;
    private final RiskGuardService riskGuardService;
    private final AdditionalAuthorizationService additionalAuthorizationService;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Value("${application.upload.profile-images-default-directory}")
    private String profileImagesDefaultDirectory;

    public String replaceProfileImage(Long userId, String newImagePath, HttpServletRequest request, String authorizationCode, String sourceEventId) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        User user = userManagerService.getUserByIdOrThrow(userId);
        riskGuardService.guard(userId, RiskTriggerType.PROFILE_IMAGE_CHANGED, user.getEmail(), sourceEventId, request);

        return profileImageWriter.replace(userId, newImagePath, activity(userId, AccountChangeActivityType.PROFILE_IMG_CHANGED, request));
    }

    public String resetProfileImage(Long userId, HttpServletRequest request, String authorizationCode, String sourceEventId) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        User user = userManagerService.getUserByIdOrThrow(userId);
        String currentImagePath = user.getProfileImagePath();

        if (currentImagePath == null || currentImagePath.contains(ProfileImageStorage.DEFAULT_PROFILE_IMAGE_FILENAME)) {
            throw new InvalidInputException("Profile image does not exist or is already default");
        }

        riskGuardService.guard(userId, RiskTriggerType.PROFILE_IMAGE_CHANGED, user.getEmail(), sourceEventId, request);
        String defaultImagePath = Paths.get(profileImagesDefaultDirectory).resolve(ProfileImageStorage.DEFAULT_PROFILE_IMAGE_FILENAME).toString();
        return profileImageWriter.reset(userId, defaultImagePath, activity(userId, AccountChangeActivityType.PROFILE_IMG_DELETED, request));
    }

    private AccountChangeActivityEvent activity(Long userId, AccountChangeActivityType type, HttpServletRequest request) {
        String ipAddress = getClientIpAddress(request);
        return new AccountChangeActivityEvent(userId, type, getBrowser(request), ipAddress,
                getLocationFromIp(ipAddress), LocalDateTime.now());
    }
}
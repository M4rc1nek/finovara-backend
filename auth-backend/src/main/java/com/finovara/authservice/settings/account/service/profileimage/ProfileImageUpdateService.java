package com.finovara.authservice.settings.account.service.profileimage;

import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProfileImageUpdateService {

    private final ProfileImageWriter profileImageWriter;
    private final AdditionalAuthorizationService additionalAuthorizationService;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    public String replaceProfileImage(Long userId, String newImagePath, HttpServletRequest request, String authorizationCode, String sourceEventId) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        return profileImageWriter.replace(userId, newImagePath, request, sourceEventId);
    }

    public String resetProfileImage(Long userId, HttpServletRequest request, String authorizationCode, String sourceEventId) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        return profileImageWriter.reset(userId, request, sourceEventId);
    }
}
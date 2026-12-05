package com.finovara.authservice.security.oauth2.service;

import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.authservice.security.oauth2.dto.GoogleOAuth2UserInfo;
import com.finovara.authservice.user.model.OAuthProvider;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.settings.factory.SettingsFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GoogleOAuth2UserService {

    private static final OAuthProvider GOOGLE_PROVIDER = OAuthProvider.GOOGLE;

    private final UserRepository userRepository;
    private final SettingsFactory settingsFactory;
    private final GoogleOAuth2UserWriter writer;

    public User synchronize(OAuth2User oauth2User) {
        GoogleOAuth2UserInfo userInfo = GoogleOAuth2UserInfo.from(oauth2User.getAttributes());

        return userRepository.findUserByOauthProviderAndProviderUserId(GOOGLE_PROVIDER, userInfo.providerUserId())
                .map(user -> synchronizeExistingGoogleUser(user, userInfo))
                .orElseGet(() -> createGoogleUser(userInfo));
    }

    private User createGoogleUser(GoogleOAuth2UserInfo userInfo) {
        if (userRepository.existsByEmailIgnoreCase(userInfo.email())) {
            throw new EntityAlreadyExistsException("User already exists");
        }

        User user = User.builder()
                .username(resolveUniqueUsername(userInfo.name(), userInfo.email()))
                .email(userInfo.email())
                .password(null)
                .createdAt(LocalDateTime.now())
                .profileImagePath(userInfo.picture())
                .oauthProvider(GOOGLE_PROVIDER)
                .providerUserId(userInfo.providerUserId())
                .build();
        user.setPasswordSet(false);

        user.setAccountSettings(settingsFactory.createDefaultAccountSettings());
        user.setSecuritySettings(settingsFactory.createDefaultSecuritySettings());

        try {
            return writer.save(user, true);
        } catch (DataIntegrityViolationException exception) {
            throw new EntityAlreadyExistsException("User already exists");
        }
    }

    private User synchronizeExistingGoogleUser(User user, GoogleOAuth2UserInfo userInfo) {
        synchronizeProfileImage(user, userInfo);
        return writer.save(user, false);
    }

    private void synchronizeProfileImage(User user, GoogleOAuth2UserInfo userInfo) {
        boolean hasCustomProfileImage = hasCustomProfileImage(user.getProfileImagePath());

        if (!hasCustomProfileImage) {
            user.setProfileImagePath(userInfo.picture());
        }
    }

    private boolean hasCustomProfileImage(String profileImagePath) {
        return StringUtils.hasText(profileImagePath) && !isRemoteProfileImagePath(profileImagePath);
    }

    private boolean isRemoteProfileImagePath(String profileImagePath) {
        return profileImagePath.startsWith("http://") || profileImagePath.startsWith("https://");
    }

    private String resolveUniqueUsername(String name, String email) {
        String baseUsername = normalizeUsername(name, email);
        if (!userRepository.existsByUsernameIgnoreCase(baseUsername)) {
            return baseUsername;
        }

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return baseUsername + "-" + suffix;
    }

    private String normalizeUsername(String name, String email) {
        if (StringUtils.hasText(name)) {
            return name.trim();
        }

        int atIndex = email.indexOf('@');
        return atIndex > 0 ? email.substring(0, atIndex) : email;
    }
}

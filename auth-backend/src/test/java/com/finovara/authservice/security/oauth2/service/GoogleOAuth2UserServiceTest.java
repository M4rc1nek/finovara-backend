package com.finovara.authservice.security.oauth2.service;

import com.finovara.contracts.user.event.account.UserCreatedEvent;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.authservice.user.model.OAuthProvider;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.settings.factory.SettingsFactory;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleOAuth2UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private SettingsFactory settingsFactory;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private GoogleOAuth2UserWriter writer;
    private GoogleOAuth2UserService googleOAuth2UserService;

    private OAuth2User oauth2User;

    private static final String PROVIDER_USER_ID = "google-123";
    private static final String EMAIL = "test@example.com";
    private static final String NAME = "Jan Kowalski";
    private static final String PICTURE = "https://picture.url/photo.jpg";

    @BeforeEach
    void setUp() {
        oauth2User = mock(OAuth2User.class);
        when(oauth2User.getAttributes()).thenReturn(buildAttributes(NAME, EMAIL, PICTURE));
        googleOAuth2UserService = new GoogleOAuth2UserService(userRepository, settingsFactory, writer);
    }

    private static Map<String, Object> buildAttributes(String name, String email, String picture) {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("sub", PROVIDER_USER_ID);
        attrs.put("email", email);
        attrs.put("picture", picture);
        if (name != null) {
            attrs.put("name", name);
        }
        return attrs;
    }

    private void stubSaveReturnsInput() {
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User user = inv.getArgument(0);
            if (user.getId() == null) {
                user.setId(1L);
            }
            return user;
        });
    }

    @Nested
    class WhenUserDoesNotExist {

        @BeforeEach
        void setUp() {
            when(userRepository.findUserByOauthProviderAndProviderUserId(OAuthProvider.GOOGLE, PROVIDER_USER_ID))
                    .thenReturn(Optional.empty());
        }

        @Test
        void shouldCreateNewUserWhenNoMatchingGoogleUserExists() {
            when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(false);
            when(userRepository.existsByUsernameIgnoreCase(NAME)).thenReturn(false);
            stubSaveReturnsInput();

            googleOAuth2UserService.synchronize(oauth2User);

            ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
            verify(userRepository).save(captor.capture());

            User saved = captor.getValue();
            assertThat(saved.getEmail()).isEqualTo(EMAIL);
            assertThat(saved.getUsername()).isEqualTo(NAME);
            assertThat(saved.getProfileImagePath()).isEqualTo(PICTURE);
            assertThat(saved.getOauthProvider()).isEqualTo(OAuthProvider.GOOGLE);
            assertThat(saved.getProviderUserId()).isEqualTo(PROVIDER_USER_ID);
            assertThat(saved.getPassword()).isNull();
            assertThat(saved.isPasswordSet()).isFalse();
        }

        @Test
        void shouldInitializeSettingsAndPublishUserCreatedEventWhenCreatingUser() {
            when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(false);
            when(userRepository.existsByUsernameIgnoreCase(NAME)).thenReturn(false);
            stubSaveReturnsInput();

            googleOAuth2UserService.synchronize(oauth2User);

            verify(settingsFactory).createDefaultAccountSettings();

            ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
            verify(outboxService).save(
                    eq("User"),
                    eq("1"),
                    eq("user.created"),
                    payloadCaptor.capture()
            );
            UserCreatedEvent event = (UserCreatedEvent) payloadCaptor.getValue();
            assertThat(event.userId()).isEqualTo(1L);
        }

        @Test
        void shouldThrowExceptionWhenEmailAlreadyExists() {
            when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(true);

            assertThatThrownBy(() -> googleOAuth2UserService.synchronize(oauth2User))
                    .isInstanceOf(EntityAlreadyExistsException.class);

            verify(userRepository, never()).save(any());
        }

        @Test
        void shouldAppendSuffixWhenBaseUsernameAlreadyTaken() {
            when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(false);
            when(userRepository.existsByUsernameIgnoreCase(NAME)).thenReturn(true);
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getUsername())
                    .startsWith(NAME + "-")
                    .hasSize(NAME.length() + 9);
        }

        @ParameterizedTest
        @MethodSource("blankNameInputs")
        void shouldFallbackToEmailPrefixWhenNameIsBlankOrMissing(String name, String email, String expectedUsername) {
            when(oauth2User.getAttributes()).thenReturn(buildAttributes(name, email, PICTURE));
            when(userRepository.existsByEmailIgnoreCase(email)).thenReturn(false);
            when(userRepository.existsByUsernameIgnoreCase(expectedUsername)).thenReturn(false);
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getUsername()).isEqualTo(expectedUsername);
        }

        static Stream<Arguments> blankNameInputs() {
            return Stream.of(
                    Arguments.of("", "test@example.com", "test"),
                    Arguments.of("   ", "test@example.com", "test"),
                    Arguments.of(null, "user@domain.com", "user")
            );
        }
    }

    @Nested
    class WhenUserAlreadyExists {

        private User existingUser;

        @BeforeEach
        void setUp() {
            existingUser = User.builder()
                    .id(1L)
                    .username(NAME)
                    .email(EMAIL)
                    .oauthProvider(OAuthProvider.GOOGLE)
                    .providerUserId(PROVIDER_USER_ID)
                    .build();

            when(userRepository.findUserByOauthProviderAndProviderUserId(OAuthProvider.GOOGLE, PROVIDER_USER_ID))
                    .thenReturn(Optional.of(existingUser));
        }

        @Test
        void shouldKeepExistingEmailWhenGoogleEmailChanges() {
            String newEmail = "newemail@example.com";
            when(oauth2User.getAttributes()).thenReturn(buildAttributes(NAME, newEmail, PICTURE));
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getEmail()).isEqualTo(EMAIL);
        }

        @Test
        void shouldUpdateRemoteProfileImageWhenGooglePictureChanges() {
            existingUser.setProfileImagePath("https://old.picture/photo.jpg");
            String newPicture = "https://new.picture/photo.jpg";
            when(oauth2User.getAttributes()).thenReturn(buildAttributes(NAME, EMAIL, newPicture));
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getProfileImagePath()).isEqualTo(newPicture);
        }

        @Test
        void shouldKeepUploadedProfileImageWhenGooglePictureChanges() {
            String uploadedProfileImage = "uploads/profile-images/custom-avatar.png";
            existingUser.setProfileImagePath(uploadedProfileImage);
            when(oauth2User.getAttributes()).thenReturn(buildAttributes(NAME, EMAIL, "https://new.picture/photo.jpg"));
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getProfileImagePath()).isEqualTo(uploadedProfileImage);
        }

        @Test
        void shouldKeepPublicLocalProfileImageUrlWhenGooglePictureChanges() {
            String publicProfileImageUrl = "/profile-images/custom-avatar.png";
            existingUser.setProfileImagePath(publicProfileImageUrl);
            when(oauth2User.getAttributes()).thenReturn(buildAttributes(NAME, EMAIL, "https://new.picture/photo.jpg"));
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getProfileImagePath()).isEqualTo(publicProfileImageUrl);
        }

        @Test
        void shouldNotCreateSettingsOrPublishEventWhenUserAlreadyExists() {
            stubSaveReturnsInput();

            googleOAuth2UserService.synchronize(oauth2User);

            verify(settingsFactory, never()).createDefaultAccountSettings();
            verify(outboxService, never()).save(any(), any(), any(), any());
        }

        @Test
        void shouldSynchronizeExistingUserWithoutCheckingEmailUniquenessWhenUserAlreadyExists() {
            stubSaveReturnsInput();

            googleOAuth2UserService.synchronize(oauth2User);

            verify(userRepository).save(existingUser);
        }

        @Test
        void shouldKeepExistingUsernameWhenGoogleNameChanges() {
            String newName = "New Name";
            when(oauth2User.getAttributes()).thenReturn(buildAttributes(newName, EMAIL, PICTURE));
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getUsername()).isEqualTo(NAME);
        }

        @Test
        void shouldNotUpdateUsernameWhenGoogleNameUnchanged() {
            stubSaveReturnsInput();

            googleOAuth2UserService.synchronize(oauth2User);

            verify(userRepository, never()).existsByUsernameAndIdNot(any(), any());
            assertThat(existingUser.getUsername()).isEqualTo(NAME);
        }

        @Test
        void shouldKeepExistingUsernameWhenGoogleNameIsTaken() {
            String newName = "Existing Name";
            when(oauth2User.getAttributes()).thenReturn(buildAttributes(newName, EMAIL, PICTURE));
            stubSaveReturnsInput();

            User result = googleOAuth2UserService.synchronize(oauth2User);

            assertThat(result.getUsername()).isEqualTo(NAME);
        }
    }
}
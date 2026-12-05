package com.finovara.authservice.settings.account.service.profileimage;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.authservice.riskverification.service.RiskGuardService;
import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class ProfileImageUpdateServiceTest {

    @Mock
    private UserManagerService userManagerService;
    @Mock
    private ProfileImageWriter writer;
    @Mock
    private AdditionalAuthorizationService authorizationService;
    @Mock
    private AdditionalAuthorizationCodeResolver codeResolver;
    @Mock
    private RiskGuardService riskGuardService;
    private MockHttpServletRequest request;
    @InjectMocks private ProfileImageUpdateService service;

    private User user;
    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("User-Agent", "Chrome/120.0");
        ReflectionTestUtils.setField(service, "profileImagesDefaultDirectory", "images");
        user = User.builder().id(1L).email("user@example.com").profileImagePath("old.png").build();
    }

    @Nested
    class ReplaceProfileImage {
        @Test
        void shouldReplaceImageAndReturnPreviousPathWhenAuthorized() {
            when(userManagerService.getUserByIdOrThrow(1L)).thenReturn(user);
            when(writer.replace(eq(1L), eq("new.png"), any())).thenReturn("old.png");

            String result = service.replaceProfileImage(1L, "new.png", request, "code", "event");

            assertEquals("old.png", result);
            verify(riskGuardService).guard(1L, RiskTriggerType.PROFILE_IMAGE_CHANGED, "user@example.com", "event", request);
            verify(writer).replace(eq(1L), eq("new.png"), any());
        }
    }

    @Nested
    class ResetProfileImage {
        @Test
        void shouldResetImageAndReturnPreviousPathWhenCustomImageExists() {
            when(userManagerService.getUserByIdOrThrow(1L)).thenReturn(user);
            when(writer.reset(eq(1L), eq("images\\UserProf.png"), any())).thenReturn("old.png");

            String result = service.resetProfileImage(1L, request, "code", "event");

            assertEquals("old.png", result);
            verify(writer).reset(eq(1L), eq("images\\UserProf.png"), any());
        }

        @Test
        void shouldThrowExceptionWhenProfileImageIsAlreadyDefault() {
            when(userManagerService.getUserByIdOrThrow(1L)).thenReturn(user);
            user.setProfileImagePath("images/UserProf.png");

            assertThrows(InvalidInputException.class, () -> service.resetProfileImage(1L, request, "code", "event"));
            verify(riskGuardService, never()).guard(any(), any(), any(), any(), any());
        }
    }
}

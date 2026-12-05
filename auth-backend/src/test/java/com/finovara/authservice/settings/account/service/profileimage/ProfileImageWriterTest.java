package com.finovara.authservice.settings.account.service.profileimage;

import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.authservice.riskverification.service.RiskGuardService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileImageWriterTest {

    @Mock
    private UserManagerService userManagerService;
    @Mock
    private OutboxService outboxService;
    @Mock
    private RiskGuardService riskGuardService;
    @Mock
    private HttpServletRequest request;

    @InjectMocks
    private ProfileImageWriter writer;

    @Nested
    class ResetProfileImage {

        @Test
        void shouldThrowExceptionWhenProfileImageIsAlreadyDefault() {
            User user = User.builder().profileImagePath("uploads/UserProf.png").build();
            when(userManagerService.getUserByIdForUpdateOrThrow(1L)).thenReturn(user);

            assertThrows(InvalidInputException.class, () -> writer.reset(1L, "uploads", null));
        }
    }
}

package com.finovara.authservice.user.service;

import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AccountDeletionServiceTest {

    @Mock private PasswordValidator passwordValidator;
    @Mock private AccountDeletionWriter accountDeletionWriter;

    @InjectMocks private AccountDeletionService service;

    @Nested
    class DeleteAccount {
        @Test
        void shouldDeleteAccountAfterPasswordValidationWhenCredentialsAreValid() {
            ConfirmPasswordDto dto = new ConfirmPasswordDto("password");

            service.deleteAccount(dto, 1L);

            verify(passwordValidator).validatePassword(1L, dto);
            verify(accountDeletionWriter).deleteAccount(1L);
        }

        @Test
        void shouldThrowExceptionWhenPasswordValidationCannotFindUser() {
            doThrow(new RequestedEntityNotFoundException("User not found"))
                    .when(passwordValidator).validatePassword(eq(1L), any());

            assertThrows(RequestedEntityNotFoundException.class,
                    () -> service.deleteAccount(new ConfirmPasswordDto("password"), 1L));
            verify(accountDeletionWriter, never()).deleteAccount(any());
        }

        @Test
        void shouldThrowExceptionWhenPasswordValidationFails() {
            doThrow(new IllegalArgumentException())
                    .when(passwordValidator).validatePassword(eq(1L), any());

            assertThrows(IllegalArgumentException.class,
                    () -> service.deleteAccount(new ConfirmPasswordDto("password"), 1L));
            verify(accountDeletionWriter, never()).deleteAccount(any());
        }
    }
}

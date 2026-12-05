package com.finovara.authservice.settings.account.service.verification;

import com.finovara.contracts.exception.badrequest.InvalidInputException;
import com.finovara.contracts.exception.unprocessablecontent.MissingRequirementException;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CredentialValidationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private CredentialValidationService credentialValidationService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setEmail("old@mail.com");
    }

    @Nested
    class ValidateEmailChange {
        static Stream<Arguments> invalidEmailsProvider() {
            return Stream.of(Arguments.of((String) null), Arguments.of(""), Arguments.of("   "));
        }

        @ParameterizedTest
        @MethodSource("invalidEmailsProvider")
        void shouldThrowExceptionWhenEmailIsEmpty(String email) {
            assertThrows(MissingRequirementException.class,
                    () -> credentialValidationService.validateEmailChange(user, email));
        }

        @Test
        void shouldThrowExceptionWhenEmailIsSameAsCurrent() {
            assertThrows(InvalidInputException.class,
                    () -> credentialValidationService.validateEmailChange(user, "OLD@mail.com"));
        }

        @Test
        void shouldThrowExceptionWhenEmailAlreadyExists() {
            when(userRepository.existsByEmailIgnoreCase("new@mail.com")).thenReturn(true);

            assertThrows(EntityAlreadyExistsException.class,
                    () -> credentialValidationService.validateEmailChange(user, "new@mail.com"));
        }

        @Test
        void shouldPassValidationWhenEmailIsValid() {
            when(userRepository.existsByEmailIgnoreCase("new@mail.com")).thenReturn(false);

            assertDoesNotThrow(() -> credentialValidationService.validateEmailChange(user, "new@mail.com"));
        }
    }

    @Nested
    class ValidateNewPassword {
        private final String currentPasswordHash = "hashedPassword";

        static Stream<Arguments> invalidPasswordsProvider() {
            return Stream.of(
                Arguments.of(null, "confirm"),
                Arguments.of("   ", "confirm"),
                Arguments.of("password123", "different"),
                Arguments.of("short", "short")
            );
        }

        @Test
        void shouldPassValidationWhenPasswordIsValid() {
            when(passwordEncoder.matches("newPassword123", currentPasswordHash)).thenReturn(false);

            assertDoesNotThrow(() -> credentialValidationService.validateNewPassword("newPassword123", "newPassword123", currentPasswordHash));
        }

        @ParameterizedTest
        @MethodSource("invalidPasswordsProvider")
        void shouldThrowExceptionWhenPasswordIsInvalid(String password, String confirm) {
            assertThrows(MissingRequirementException.class,
                    () -> credentialValidationService.validateNewPassword(password, confirm, currentPasswordHash));
        }

        @Test
        void shouldThrowExceptionWhenPasswordIsSameAsCurrent() {
            when(passwordEncoder.matches("password123", currentPasswordHash)).thenReturn(true);

            assertThrows(MissingRequirementException.class,
                    () -> credentialValidationService.validateNewPassword("password123", "password123", currentPasswordHash));
            verify(passwordEncoder).matches("password123", currentPasswordHash);
        }
    }
}
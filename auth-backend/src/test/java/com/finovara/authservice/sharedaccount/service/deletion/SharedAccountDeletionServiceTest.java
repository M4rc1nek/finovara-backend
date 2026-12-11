package com.finovara.authservice.sharedaccount.service.deletion;

import com.finovara.authservice.sharedaccount.model.SharedAccount;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.authservice.util.deletion.AccountRemovalTemplate;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SharedAccountDeletionServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long SHARED_ACCOUNT_ID = 10L;
    private static final String USERNAME = "anna";
    private static final String PASSWORD = "password";
    private static final ConfirmPasswordDto CONFIRM_PASSWORD_DTO = new ConfirmPasswordDto(PASSWORD);

    @Mock
    private UserManagerService userManagerService;

    @Mock
    private PasswordValidator passwordValidator;

    @Mock
    private SharedAccountMemberRepository sharedAccountMemberRepository;

    @Mock
    private AccountRemovalTemplate accountRemovalTemplate;

    @InjectMocks
    private SharedAccountDeletionService service;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder().id(USER_ID).username(USERNAME).email("a@x.com").build();
    }

    @Nested
    class LeaveSharedAccount {

        @Test
        void shouldThrowExceptionWhenUserHasNoMembership() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(sharedAccountMemberRepository.findSharedAccountIdByUserId(USER_ID)).thenReturn(Optional.empty());

            assertThrows(RequestedEntityNotFoundException.class,
                    () -> service.leaveSharedAccount(USER_ID, CONFIRM_PASSWORD_DTO));

            verifyNoInteractions(passwordValidator, accountRemovalTemplate);
        }

        @Test
        void shouldValidatePasswordAndHandleSharedAccountLeaveWhenMemberExists() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(sharedAccountMemberRepository.findSharedAccountIdByUserId(USER_ID)).thenReturn(Optional.of(SHARED_ACCOUNT_ID));

            service.leaveSharedAccount(USER_ID, CONFIRM_PASSWORD_DTO);

            verify(passwordValidator).validatePassword(USER_ID, CONFIRM_PASSWORD_DTO);
            verify(accountRemovalTemplate).handleSharedAccountLeave(SHARED_ACCOUNT_ID, USER_ID, USERNAME);
        }

        @Test
        void shouldNotHandleSharedAccountLeaveWhenPasswordValidationFails() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(sharedAccountMemberRepository.findSharedAccountIdByUserId(USER_ID)).thenReturn(Optional.of(SHARED_ACCOUNT_ID));
            doThrow(new IllegalArgumentException("Invalid password"))
                    .when(passwordValidator).validatePassword(USER_ID, CONFIRM_PASSWORD_DTO);

            assertThrows(IllegalArgumentException.class,
                    () -> service.leaveSharedAccount(USER_ID, CONFIRM_PASSWORD_DTO));

            verifyNoInteractions(accountRemovalTemplate);
        }

        @Test
        void shouldRethrowOptimisticLockingFailureWhenSharedAccountChangesConcurrently() {
            when(userManagerService.getUserByIdOrThrow(USER_ID)).thenReturn(user);
            when(sharedAccountMemberRepository.findSharedAccountIdByUserId(USER_ID)).thenReturn(Optional.of(SHARED_ACCOUNT_ID));
            ObjectOptimisticLockingFailureException failure =
                    new ObjectOptimisticLockingFailureException(SharedAccount.class, SHARED_ACCOUNT_ID);
            doThrow(failure)
                    .when(accountRemovalTemplate).handleSharedAccountLeave(SHARED_ACCOUNT_ID, USER_ID, USERNAME);

            ObjectOptimisticLockingFailureException thrown = assertThrows(
                    ObjectOptimisticLockingFailureException.class,
                    () -> service.leaveSharedAccount(USER_ID, CONFIRM_PASSWORD_DTO));

            assertSame(failure, thrown);
            verify(passwordValidator).validatePassword(USER_ID, CONFIRM_PASSWORD_DTO);
            verify(accountRemovalTemplate).handleSharedAccountLeave(SHARED_ACCOUNT_ID, USER_ID, USERNAME);
        }
    }
}

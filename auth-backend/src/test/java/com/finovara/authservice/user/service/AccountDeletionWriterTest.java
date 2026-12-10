package com.finovara.authservice.user.service;

import com.finovara.authservice.sharedaccount.model.SharedAccount;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.deletion.AccountRemovalTemplate;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.util.sharedaccount.invitation.SharedAccountInvitationManager;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountDeletionWriterTest {

    private static final Long USER_ID = 10L;
    private static final Long SHARED_ACCOUNT_ID = 20L;

    @Mock
    private OutboxService outboxService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SharedAccountRepository sharedAccountRepository;

    @Mock
    private SharedAccountMemberRepository sharedAccountMemberRepository;

    @Mock
    private SharedAccountInvitationRepository sharedAccountInvitationRepository;
    @Mock
    private SharedAccountInvitationManager sharedAccountInvitationManager;

    @Mock
    private AccountRemovalTemplate accountRemovalTemplate;

    @Mock
    private UserManagerService userManagerService;

    @InjectMocks
    private AccountDeletionWriter writer;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(USER_ID)
                .username("user")
                .email("user@example.com")
                .build();
    }

    @Nested
    class DeleteAccount {

        @Test
        void shouldLockSharedAccountBeforeUserWhenUserBelongsToSharedAccount() {
            when(sharedAccountRepository.findByMemberUserIdForUpdate(USER_ID))
                    .thenReturn(Optional.of(SharedAccount.builder().id(SHARED_ACCOUNT_ID).build()));
            User otherUser = User.builder().id(30L).username("other").build();
            when(sharedAccountMemberRepository.findUserIdsByAccountId(SHARED_ACCOUNT_ID))
                    .thenReturn(List.of(USER_ID, 30L));
            when(userManagerService.getUsersByIdsForUpdateOrThrow(List.of(USER_ID, 30L, USER_ID)))
                    .thenReturn(List.of(user, otherUser));
            when(sharedAccountInvitationManager.getAllInvolvingUsers(List.of(USER_ID))).thenReturn(List.of());
            when(sharedAccountInvitationRepository.findByIdsForUpdate(List.of())).thenReturn(List.of());

            writer.deleteAccount(USER_ID);

            InOrder lockOrder = inOrder(sharedAccountRepository, userManagerService);
            lockOrder.verify(sharedAccountRepository).findByMemberUserIdForUpdate(USER_ID);
            lockOrder.verify(userManagerService).getUsersByIdsForUpdateOrThrow(List.of(USER_ID, 30L, USER_ID));
            verify(sharedAccountMemberRepository).findUserIdsByAccountId(SHARED_ACCOUNT_ID);
            verify(accountRemovalTemplate).handleSharedAccountRemovalWithNotification(
                    SHARED_ACCOUNT_ID, USER_ID, "user");
        }
    }
}

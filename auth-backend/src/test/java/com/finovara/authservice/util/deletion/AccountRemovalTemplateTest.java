package com.finovara.authservice.util.deletion;

import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountRepository;
import com.finovara.authservice.sharedaccount.model.SharedAccount;
import com.finovara.authservice.sharedaccount.model.SharedAccountMember;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.util.sharedaccount.member.SharedAccountMemberManager;
import com.finovara.contracts.mainaccount.activity.event.sharedaccount.SharedAccountChangeHistoryActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SharedAccountChangeHistoryActivityType;
import com.finovara.contracts.sharedaccount.SharedRole;
import com.finovara.contracts.outbox.OutboxService;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountRemovalTemplateTest {

    @Mock private OutboxService outboxService;
    @Mock private SharedAccountRepository sharedAccountRepository;
    @Mock private SharedAccountMemberRepository memberRepository;
    @Mock private UserManagerService userManagerService;
    @Mock private SharedAccountMemberManager sharedAccountMemberManager;
    @InjectMocks private AccountRemovalTemplate template;

    @Nested
    class HandleSharedAccountLeave {
        @Test
        void shouldPublishLeaveActivityWhenSharedAccountWasAlreadyRemoved() {
            when(sharedAccountRepository.findByIdForUpdate(10L)).thenReturn(Optional.empty());

            template.handleSharedAccountLeave(10L, 1L, "anna");

            ArgumentCaptor<SharedAccountChangeHistoryActivityEvent> event =
                    ArgumentCaptor.forClass(SharedAccountChangeHistoryActivityEvent.class);
            verify(outboxService).save(eq("User"), eq("1"), eq("shared-account.changed"), event.capture());
            assertEquals(SharedAccountChangeHistoryActivityType.LEFT_SHARED_ACCOUNT, event.getValue().type());
        }

        @Test
        void shouldLockAvailableUsersBeforeRemovingIncompleteAccountAndClearingFlagsWhenProcessingRemoval() {
            Long accountId = 10L;
            Long actingUserId = 1L;
            SharedAccount account = SharedAccount.builder().id(accountId).build();
            SharedAccountMember member = SharedAccountMember.builder()
                    .userId(actingUserId)
                    .role(SharedRole.OWNER)
                    .build();
            User user = User.builder().id(actingUserId).hasSharedAccount(true).build();

            when(sharedAccountRepository.findByIdForUpdate(accountId)).thenReturn(Optional.of(account));
            when(memberRepository.findMembersByAccountId(accountId)).thenReturn(List.of(member));
            when(userManagerService.getUsersByIdsForUpdateOrThrow(List.of(actingUserId))).thenReturn(List.of(user));
            when(sharedAccountRepository.findByIdAndUserId(accountId, actingUserId)).thenReturn(Optional.of(account));
            when(sharedAccountMemberManager.findByUserId(actingUserId)).thenReturn(Optional.of(member));

            template.handleSharedAccountLeave(accountId, actingUserId, "anna");

            verify(userManagerService).getUsersByIdsForUpdateOrThrow(List.of(actingUserId));
            assertFalse(user.isHasSharedAccount());
        }
    }
}

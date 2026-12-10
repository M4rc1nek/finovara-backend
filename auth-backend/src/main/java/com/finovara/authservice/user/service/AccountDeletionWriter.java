package com.finovara.authservice.user.service;

import com.finovara.authservice.sharedaccount.model.SharedAccount;
import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.deletion.AccountRemovalTemplate;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.util.sharedaccount.invitation.SharedAccountInvitationManager;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.user.event.account.UserAccountDeletedEvent;
import com.finovara.contracts.util.notification.ActionEmailEventType;
import com.finovara.contracts.util.notification.event.SendEmailEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AccountDeletionWriter {

    private final UserRepository userRepository;
    private final OutboxService outboxService;
    private final SharedAccountRepository sharedAccountRepository;
    private final SharedAccountMemberRepository sharedAccountMemberRepository;
    private final SharedAccountInvitationRepository sharedAccountInvitationRepository;
    private final SharedAccountInvitationManager sharedAccountInvitationManager;
    private final AccountRemovalTemplate accountRemovalTemplate;
    private final UserManagerService userManagerService;

    @Transactional
    public void deleteAccount(Long userId) {
        Optional<Long> sharedAccountId = sharedAccountRepository.findByMemberUserIdForUpdate(userId)
                .map(SharedAccount::getId);

        List<Long> userIdsToLock = sharedAccountId
                .map(sharedAccountMemberRepository::findUserIdsByAccountId)
                .orElseGet(List::of);
        List<User> lockedUsers = userManagerService.getUsersByIdsForUpdateOrThrow(
                Stream.concat(userIdsToLock.stream(), Stream.of(userId)).toList());
        User user = lockedUsers.stream()
                .filter(lockedUser -> lockedUser.getId().equals(userId))
                .findFirst()
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
        List<SharedAccountInvitation> invitations =
                sharedAccountInvitationManager.getAllInvolvingUsers(List.of(userId));
        List<SharedAccountInvitation> invitationsForUpdate = sharedAccountInvitationRepository
                .findByIdsForUpdate(invitations.stream().map(SharedAccountInvitation::getId).sorted().toList());

        sharedAccountId.ifPresent(accountId -> accountRemovalTemplate.handleSharedAccountRemovalWithNotification(
                accountId, userId, user.getUsername()));

        sharedAccountInvitationRepository.deleteAll(invitationsForUpdate);

        outboxService.save("User", userId.toString(), "notification.email.send",
                new SendEmailEvent(userId, user.getUsername(), user.getEmail(), ActionEmailEventType.ACCOUNT_DELETED, Map.of()));
        outboxService.save("User", userId.toString(), "user-account.deleted",
                new UserAccountDeletedEvent(userId));

        userRepository.delete(user);
    }
}

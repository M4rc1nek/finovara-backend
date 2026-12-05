package com.finovara.authservice.user.service;

import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.authservice.util.deletion.AccountRemovalTemplate;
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

@Service
@RequiredArgsConstructor
public class AccountDeletionWriter {

    private final UserRepository userRepository;
    private final OutboxService outboxService;
    private final SharedAccountMemberRepository sharedAccountMemberRepository;
    private final SharedAccountInvitationRepository sharedAccountInvitationRepository;
    private final AccountRemovalTemplate accountRemovalTemplate;

    @Transactional
    public void deleteAccount(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User not found"));
        List<SharedAccountInvitation> invitations =
                sharedAccountInvitationRepository.findAllInvolvingUsers(List.of(userId));
        List<SharedAccountInvitation> invitationsForUpdate = sharedAccountInvitationRepository
                .findByIdsForUpdate(invitations.stream().map(SharedAccountInvitation::getId).sorted().toList());

        sharedAccountMemberRepository.findByUserId(userId)
                .ifPresent(member -> accountRemovalTemplate.handleSharedAccountRemovalWithNotification(
                        member.getSharedAccount().getId(), userId, user.getUsername()));

        sharedAccountInvitationRepository.deleteAll(invitationsForUpdate);

        outboxService.save("User", userId.toString(), "notification.email.send",
                new SendEmailEvent(userId, user.getUsername(), user.getEmail(), ActionEmailEventType.ACCOUNT_DELETED, Map.of()));
        outboxService.save("User", userId.toString(), "user-account.deleted",
                new UserAccountDeletedEvent(userId));

        userRepository.delete(user);
    }
}

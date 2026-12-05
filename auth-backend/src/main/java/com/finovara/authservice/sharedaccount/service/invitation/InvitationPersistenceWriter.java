package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.sharedaccount.event.invitation.UserSentSharedAccountInvitationEvent;
import com.finovara.contracts.mainaccount.activity.event.sharedaccount.SharedAccountChangeHistoryActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SharedAccountChangeHistoryActivityType;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvitationPersistenceWriter {

    private final UserRepository userRepository;
    private final SharedAccountInvitationRepository invitationRepository;
    private final SharedAccountMemberRepository memberRepository;
    private final OutboxService outboxService;

    @Transactional
    public void send(Long inviterUserId, Long inviteeUserId, LocalDateTime expiresAt, LocalDateTime createdAt,
                     UserDataDto inviter, UserDataDto invitee) {
        if (userRepository.findAllByIdForUpdate(List.of(inviterUserId, inviteeUserId)).size() != 2) {
            throw new RequestedEntityNotFoundException("User not found");
        }

        if (memberRepository.existsByUserIdIn(List.of(inviterUserId, inviteeUserId))) {
            throw new EntityAlreadyExistsException("One of the users already belongs to a shared account");
        }
        if (invitationRepository.findInvitationBetweenUsers(inviterUserId, inviteeUserId).isPresent()) {
            throw new EntityAlreadyExistsException("Invitation already exists between these users!");
        }

        SharedAccountInvitation invitation = SharedAccountInvitation.builder()
                .inviterUserId(inviterUserId)
                .inviteeUserId(inviteeUserId)
                .expiresAt(expiresAt)
                .createdAt(createdAt)
                .build();
        invitationRepository.save(invitation);

        outboxService.save("User", inviterUserId.toString(), "shared-account.changed",
                new SharedAccountChangeHistoryActivityEvent(inviterUserId, SharedAccountChangeHistoryActivityType.SENT_INVITATION,
                        null, invitee.username(), invitee.email(), createdAt));

        outboxService.save("User", inviterUserId.toString(), "notification.shared-account.invitation-sent",
                new UserSentSharedAccountInvitationEvent(inviteeUserId, inviter.username()));
    }
}

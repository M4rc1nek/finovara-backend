package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.mainaccount.activity.event.sharedaccount.SharedAccountChangeHistoryActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SharedAccountChangeHistoryActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.sharedaccount.event.invitation.UserSentSharedAccountInvitationEvent;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvitationWriter {

    private final SharedAccountInvitationRepository sharedAccountInvitationRepository;
    private final InvitationValidator invitationValidator;
    private final UserRepository userRepository;
    private final OutboxService outboxService;

    @Value("${shared-account.invitation.expiration-hours}")
    private int invitationExpirationHours;

    @Transactional
    public void send(Long inviterUserId, Long inviteeUserId) {
        LocalDateTime now = LocalDateTime.now();
        invitationValidator.validateSendInvitation(inviterUserId, inviteeUserId);

        Map<Long, UserDataDto> usersById = userRepository.findBasicInfoByIds(List.of(inviterUserId, inviteeUserId))
                .stream()
                .collect(Collectors.toMap(UserDataDto::id, Function.identity()));

        UserDataDto inviter = Optional.ofNullable(usersById.get(inviterUserId))
                .orElseThrow(() -> new RequestedEntityNotFoundException("Inviter not found"));

        UserDataDto invitee = Optional.ofNullable(usersById.get(inviteeUserId))
                .orElseThrow(() -> new RequestedEntityNotFoundException("Invitee not found"));

        SharedAccountInvitation invitation = SharedAccountInvitation.builder()
                .inviterUserId(inviterUserId)
                .inviteeUserId(inviteeUserId)
                .expiresAt(now.plusHours(invitationExpirationHours))
                .createdAt(now)
                .build();

        try {
            sharedAccountInvitationRepository.save(invitation);
        } catch (DataIntegrityViolationException exception) {
            throw new EntityAlreadyExistsException("Invitation already exists between these users!");
        }

        outboxService.save("User", inviterUserId.toString(), "shared-account.changed",
                new SharedAccountChangeHistoryActivityEvent(inviterUserId, SharedAccountChangeHistoryActivityType.SENT_INVITATION, null, invitee.username(), invitee.email(), now));

        outboxService.save("User", inviterUserId.toString(), "notification.shared-account.invitation-sent",
                new UserSentSharedAccountInvitationEvent(inviteeUserId, inviter.username()));

        log.info("Created invitation id={}, inviterUserId={}, inviteeUserId={}", invitation.getId(), inviterUserId, inviteeUserId);
    }
}

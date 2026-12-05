package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.sharedaccount.dto.ExpiredInvitationDto;
import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.sharedaccount.event.invitation.SharedAccountInvitationExpiredEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InvitationExpirationWriter {

    private final SharedAccountInvitationRepository sharedAccountInvitationRepository;
    private final OutboxService outboxService;

    @Transactional
    public int expire(List<ExpiredInvitationDto> expired) {
        List<SharedAccountInvitation> invitations = sharedAccountInvitationRepository
                .findByIdsForUpdate(expired.stream().map(ExpiredInvitationDto::id).toList());
        if (invitations.isEmpty()) {
            return 0;
        }

        sharedAccountInvitationRepository.deleteAll(invitations);
        Map<Long, ExpiredInvitationDto> expiredById = expired.stream().collect(Collectors.toMap(ExpiredInvitationDto::id, Function.identity()));

        invitations.stream()
                .map(invitation -> expiredById.get(invitation.getId()))
                .filter(Objects::nonNull)
                .forEach(invitation -> outboxService.save("User", invitation.inviterUserId().toString(),
                        "notification.shared-account.invitation-expired",
                        new SharedAccountInvitationExpiredEvent(invitation.inviterUserId(), invitation.inviteeUsername())));
        return invitations.size();
    }
}

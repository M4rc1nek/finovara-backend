package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.exception.conflict.EntityAlreadyExistsException;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvitationOperations {

    private final InvitationValidator invitationValidator;
    private final UserManagerService userManagerService;
    private final InvitationPersistenceWriter invitationPersistenceWriter;

    @Value("${shared-account.invitation.expiration-hours}")
    private int invitationExpirationHours;

    public void send(Long inviterUserId, Long inviteeUserId) {
        LocalDateTime now = LocalDateTime.now();
        invitationValidator.validateSendInvitation(inviterUserId, inviteeUserId);

        Map<Long, UserDataDto> usersById = userManagerService.getUserDataByIds(List.of(inviterUserId, inviteeUserId))
                .stream()
                .collect(Collectors.toMap(UserDataDto::id, Function.identity()));

        UserDataDto inviter = Optional.ofNullable(usersById.get(inviterUserId))
                .orElseThrow(() -> new RequestedEntityNotFoundException("Inviter not found"));

        UserDataDto invitee = Optional.ofNullable(usersById.get(inviteeUserId))
                .orElseThrow(() -> new RequestedEntityNotFoundException("Invitee not found"));

        try {
            invitationPersistenceWriter.send(inviterUserId, inviteeUserId, now.plusHours(invitationExpirationHours), now, inviter, invitee);
        } catch (DataIntegrityViolationException exception) {
            throw new EntityAlreadyExistsException("Invitation already exists between these users!");
        }

        log.info("Created invitation for inviterUserId={}, inviteeUserId={}", inviterUserId, inviteeUserId);
    }
}

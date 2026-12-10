package com.finovara.authservice.util.deletion;

import com.finovara.authservice.sharedaccount.context.SharedAccountUsers;
import com.finovara.authservice.sharedaccount.dto.SharedAccountDetailsDto;
import com.finovara.authservice.sharedaccount.model.SharedAccount;
import com.finovara.authservice.sharedaccount.model.SharedAccountMember;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.authservice.util.sharedaccount.member.SharedAccountMemberManager;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.mainaccount.activity.event.sharedaccount.SharedAccountChangeHistoryActivityEvent;
import com.finovara.contracts.mainaccount.activity.model.SharedAccountChangeHistoryActivityType;
import com.finovara.contracts.outbox.OutboxService;
import com.finovara.contracts.sharedaccount.SharedRole;
import com.finovara.contracts.sharedaccount.event.deletion.NotificationSharedAccountDeletedEvent;
import com.finovara.contracts.sharedaccount.event.deletion.NotificationSharedAccountLeftEvent;
import com.finovara.contracts.sharedaccount.event.deletion.SharedAccountDeletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.Optional.ofNullable;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountRemovalTemplate {

    private final OutboxService outboxService;
    private final SharedAccountRepository sharedAccountRepository;
    private final SharedAccountMemberRepository sharedAccountMemberRepository;
    private final UserManagerService userManagerService;
    private final SharedAccountMemberManager sharedAccountMemberManager;

    @Transactional
    public void handleSharedAccountRemovalWithNotification(
            Long accountId, Long actingUserId, String actingUsername) {

        Optional<SharedAccountRemovalResult> result = handleSharedAccountRemoval(accountId, actingUserId);

        result.ifPresent(removal -> {
            Long remainingUserId = removal.details().remainingUserId();
            outboxService.save("User", remainingUserId.toString(), "notification.shared-account.deleted",
                    new NotificationSharedAccountDeletedEvent(accountId, remainingUserId, actingUsername));
        });
    }

    @Transactional
    public void handleSharedAccountLeave(Long accountId, Long actingUserId, String actingUsername) {

        Optional<SharedAccountRemovalResult> result = handleSharedAccountRemoval(accountId, actingUserId);
        result.ifPresent(removal -> {
            Optional<User> coFounder = ofNullable(removal.users().getParticualUser(actingUserId));
            coFounder.ifPresent(recipient -> outboxService.save("User", recipient.getId().toString(),
                    "notification.shared-account.left",
                    new NotificationSharedAccountLeftEvent(accountId, recipient.getId(), actingUsername)));
        });

        Optional<User> coFounder = result.map(removal -> removal.users().getParticualUser(actingUserId));
        outboxService.save("User", actingUserId.toString(), "shared-account.changed",
                new SharedAccountChangeHistoryActivityEvent(actingUserId,
                        SharedAccountChangeHistoryActivityType.LEFT_SHARED_ACCOUNT, null,
                        coFounder.map(User::getUsername).orElse(null),
                        coFounder.map(User::getEmail).orElse(null), LocalDateTime.now()));
    }

    private Optional<SharedAccountRemovalResult> handleSharedAccountRemoval(Long accountId, Long actingUserId) {
        if (sharedAccountRepository.findByIdForUpdate(accountId).isEmpty()) {
            log.info("Shared account accountId={} was already deleted by a concurrent transaction. Skipping.", accountId);
            return Optional.empty();
        }

        SharedAccountDetailsDto details = getAccountDetails(accountId, actingUserId);
        List<Long> userIds = Stream.of(details.ownerId(), details.memberId())
                .filter(Objects::nonNull)
                .toList();
        List<User> usersToUpdate = userManagerService.getUsersByIdsForUpdateOrThrow(userIds);

        if (details.ownerId() == null || details.memberId() == null) {
            log.warn("Incomplete shared account members for accountId={}. Skipping event propagation.", accountId);
            deleteAccount(accountId, actingUserId);
            clearHasSharedAccountFlags(usersToUpdate);
            return Optional.empty();
        }

        Map<Long, User> usersById = usersToUpdate.stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        SharedAccountUsers users = new SharedAccountUsers(usersById.get(details.ownerId()), usersById.get(details.memberId()));

        outboxService.save("User", details.ownerId().toString(), "shared-account.deleted",
                new SharedAccountDeletedEvent(accountId, details.ownerId(), details.memberId(), details.remainingUserId(),
                        users.owner().getUsername(), users.owner().getEmail(),
                        users.member().getUsername(), users.member().getEmail()));

        deleteAccount(accountId, actingUserId);
        clearHasSharedAccountFlags(usersToUpdate);

        log.info("Shared account removed, accountId={}, ownerId={}, memberId={}, remainingUserId={}",
                accountId, details.ownerId(), details.memberId(), details.remainingUserId());

        return Optional.of(new SharedAccountRemovalResult(details, users));
    }

    private void deleteAccount(Long accountId, Long actingUserId) {
        SharedAccount sharedAccount = sharedAccountRepository.findByIdAndUserId(accountId, actingUserId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Shared account not found"));
        SharedAccountMember sharedAccountMember = sharedAccountMemberManager.findByUserId(actingUserId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("Shared account member not found"));
        sharedAccountMemberRepository.delete(sharedAccountMember);
        sharedAccountRepository.delete(sharedAccount);
    }

    private void clearHasSharedAccountFlags(List<User> users) {
        users.forEach(user -> user.setHasSharedAccount(false));
    }

    private SharedAccountDetailsDto getAccountDetails(Long accountId, Long actingUserId) {
        List<SharedAccountMember> members = sharedAccountMemberRepository.findMembersByAccountId(accountId);

        Long ownerId = extractUserIdByRoleSafe(members, SharedRole.OWNER);
        Long memberId = extractUserIdByRoleSafe(members, SharedRole.MEMBER);

        Long remainingUserId = actingUserId.equals(ownerId) ? memberId : ownerId;

        return new SharedAccountDetailsDto(remainingUserId, ownerId, memberId);
    }

    private Long extractUserIdByRoleSafe(List<SharedAccountMember> members, SharedRole role) {
        return members.stream()
                .filter(m -> m.getRole() == role)
                .map(SharedAccountMember::getUserId)
                .findFirst()
                .orElse(null);
    }
}
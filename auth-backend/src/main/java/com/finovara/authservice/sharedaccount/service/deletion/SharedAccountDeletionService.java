package com.finovara.authservice.sharedaccount.service.deletion;

import com.finovara.authservice.sharedaccount.model.SharedAccountMember;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.authservice.user.model.User;
import com.finovara.authservice.util.confirmationpassword.service.PasswordValidator;
import com.finovara.authservice.util.deletion.AccountRemovalTemplate;
import com.finovara.authservice.util.deletion.SharedAccountRemovalResult;
import com.finovara.authservice.util.user.service.UserManagerService;
import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SharedAccountDeletionService {

    private final UserManagerService userManagerService;
    private final PasswordValidator passwordValidator;
    private final SharedAccountMemberRepository sharedAccountMemberRepository;
    private final AccountRemovalTemplate accountRemovalTemplate;

    public void leaveSharedAccount(Long actingUserId, ConfirmPasswordDto dto) {
        User actingUser = userManagerService.getUserByIdOrThrow(actingUserId);
        Long accountId = sharedAccountMemberRepository.findSharedAccountIdByUserId(actingUserId)
                .orElseThrow(() -> new RequestedEntityNotFoundException("User is not a member of any shared account"));

        passwordValidator.validatePassword(actingUser.getId(), dto);

        try {
            accountRemovalTemplate.handleSharedAccountLeave(accountId, actingUserId, actingUser.getUsername());
        } catch (ObjectOptimisticLockingFailureException exception) {
            log.warn("Concurrent modification detected while leaving shared account, actingUserId={}. " +
                    "The other party likely deleted/left the shared account at the same time.", actingUserId);
            throw exception;
        }
        log.info("User left shared account. actingUserId={}", actingUserId);
    }
}

package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.sharedaccount.dto.InvitationResponse;
import com.finovara.authservice.sharedaccount.dto.SharedAccountStatusDto;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import com.finovara.authservice.sharedaccount.repository.SharedAccountMemberRepository;
import com.finovara.contracts.user.authorization.dto.UserDataDto;
import com.finovara.authservice.user.repository.UserRepository;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class InvitationService {

    private final SharedAccountMemberRepository sharedAccountMemberRepository;
    private final UserRepository userRepository;
    private final SharedAccountInvitationRepository sharedAccountInvitationRepository;
    private final InvitationWriter invitationWriter;
    private final AdditionalAuthorizationService additionalAuthorizationService;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    @Value("${shared-account.search.page-size}")
    private int pageSize;

    @Value("${shared-account.invitation.page-size}")
    private int invitationPageSize;

    @Value("${shared-account.min-search-query}")
    private int minSearchQueryLength;

    @Transactional(readOnly = true)
    public List<UserDataDto> searchUser(String query, Long currentUserId, int page) {
        if (query == null || query.trim().length() < minSearchQueryLength) {
            return List.of();
        }
        return userRepository.searchByUsernameOrEmail(query.trim(), currentUserId, PageRequest.of(page, pageSize));
    }

    public SharedAccountStatusDto hasSharedAccount(Long userId) {
        return sharedAccountMemberRepository.findByUserId(userId)
                .map(member -> new SharedAccountStatusDto(true, member.getSharedAccount().getId()))
                .orElseGet(() -> new SharedAccountStatusDto(false, null));
    }

    public void sendInvitation(Long inviterUserId, Long inviteeUserId, String authorizationCode) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(inviterUserId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        invitationWriter.send(inviterUserId, inviteeUserId);
    }

    public List<InvitationResponse> getPendingInvitations(Long userId, int page) {
        return sharedAccountInvitationRepository.findInvitationWithInviterUsername(userId, PageRequest.of(page, invitationPageSize));
    }
}
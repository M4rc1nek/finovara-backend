package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.settings.security.operationauthorization.service.AdditionalAuthorizationService;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InvitationResponseService {

    private final InvitationResponseWriter invitationResponseWriter;
    private final AdditionalAuthorizationService additionalAuthorizationService;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;

    public void acceptInvite(Long inviteeUserId, Long invitationId, String authorizationCode) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(inviteeUserId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        invitationResponseWriter.accept(inviteeUserId, invitationId);
    }

    public void rejectInvite(Long inviteeUserId, Long invitationId, String authorizationCode) {
        additionalAuthorizationService.confirmAdditionalAuthorizationCode(inviteeUserId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        invitationResponseWriter.reject(inviteeUserId, invitationId);
    }
}
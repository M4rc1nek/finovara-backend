package com.finovara.authservice.util.sharedaccount.invitation;

import com.finovara.authservice.sharedaccount.model.SharedAccountInvitation;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class SharedAccountInvitationManager {
    private final SharedAccountInvitationRepository sharedAccountInvitationRepository;

    public List<SharedAccountInvitation> getAllInvolvingUsers(List<Long> userIds) {
        return sharedAccountInvitationRepository.findAllInvolvingUsers(userIds);
    }
}

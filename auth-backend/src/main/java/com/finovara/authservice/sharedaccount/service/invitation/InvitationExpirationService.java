package com.finovara.authservice.sharedaccount.service.invitation;

import com.finovara.authservice.sharedaccount.dto.ExpiredInvitationDto;
import com.finovara.authservice.sharedaccount.repository.SharedAccountInvitationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvitationExpirationService {

    private final SharedAccountInvitationRepository sharedAccountInvitationRepository;
    private final InvitationExpirationWriter writer;

    public int expireBatch(LocalDateTime now, int batchSize) {
        List<ExpiredInvitationDto> expired =
                sharedAccountInvitationRepository.findExpired(now, PageRequest.of(0, batchSize));

        if (expired.isEmpty()) {
            return 0;
        }

        return writer.expire(expired);
    }
}
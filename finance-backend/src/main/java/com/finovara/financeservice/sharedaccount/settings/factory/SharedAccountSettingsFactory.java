package com.finovara.financeservice.sharedaccount.settings.factory;

import com.finovara.financeservice.sharedaccount.settings.SharedAccountSettingsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SharedAccountSettingsFactory {

    private final SharedAccountSettingsRepository sharedAccountSettingsRepository;
    private final SharedAccountSettingsWriter sharedAccountSettingsWriter;

    public void createDefaultSharedAccountSettingsIfNotExist(Long ownerId, Long memberId) {
        try {
            sharedAccountSettingsWriter.createDefault(ownerId, memberId);
            log.info("Shared Account settings created for ownerId={}, memberId={}", ownerId, memberId);
        } catch (DataIntegrityViolationException dataIntegrityViolationException) {
            if (sharedAccountSettingsRepository.findAllByOwnerIdAndMemberId(ownerId, memberId).isEmpty()) {
                throw dataIntegrityViolationException;
            }
            log.debug("Shared Account settings already exist for ownerId={}, memberId={}", ownerId, memberId);
        }
    }
}

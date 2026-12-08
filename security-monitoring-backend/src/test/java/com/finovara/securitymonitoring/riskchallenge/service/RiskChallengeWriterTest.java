package com.finovara.securitymonitoring.riskchallenge.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.securitymonitoring.exception.conflict.RiskOperationStateException;
import com.finovara.securitymonitoring.riskchallenge.dto.ChallengeConfirmationResponse;
import com.finovara.securitymonitoring.riskengine.model.RiskOperation;
import com.finovara.securitymonitoring.riskengine.repository.RiskOperationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskChallengeWriterTest {

    private static final Long OPERATION_ID = 100L;
    private static final String CODE = "123456";

    @Mock
    private RiskOperationRepository riskOperationRepository;
    @Mock
    private RiskOperation operation;

    @Test
    void shouldPersistEmailCodeAndExpiryOnLockedOperation() {
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(10);
        when(riskOperationRepository.findByIdForUpdate(OPERATION_ID)).thenReturn(Optional.of(operation));

        writer().saveEmailCode(OPERATION_ID, CODE, expiresAt);

        verify(operation).setEmailCode(CODE);
        verify(operation).setEmailCodeExpiresAt(expiresAt);
        verify(riskOperationRepository).save(operation);
    }

    @Test
    void shouldConfirmPasswordAndReturnCurrentVerificationState() {
        when(riskOperationRepository.findByIdForUpdate(OPERATION_ID)).thenReturn(Optional.of(operation));
        when(operation.requiresPassword()).thenReturn(true);
        when(operation.getId()).thenReturn(OPERATION_ID);
        when(operation.isFullyVerified()).thenReturn(true);

        ChallengeConfirmationResponse response = writer().confirmPassword(OPERATION_ID);

        assertEquals(new ChallengeConfirmationResponse(OPERATION_ID, true), response);
        verify(operation).setPasswordConfirmed(true);
        verify(riskOperationRepository).save(operation);
    }

    @Test
    void shouldRejectPasswordConfirmationIfChallengeIsNoLongerRequired() {
        when(riskOperationRepository.findByIdForUpdate(OPERATION_ID)).thenReturn(Optional.of(operation));
        when(operation.requiresPassword()).thenReturn(false);

        assertThrows(RiskOperationStateException.class, () -> writer().confirmPassword(OPERATION_ID));

        verify(riskOperationRepository, never()).save(operation);
    }

    @Test
    void shouldFailWhenOperationDoesNotExist() {
        when(riskOperationRepository.findByIdForUpdate(OPERATION_ID)).thenReturn(Optional.empty());

        assertThrows(RequestedEntityNotFoundException.class, () -> writer().confirmPassword(OPERATION_ID));
    }

    private RiskChallengeWriter writer() {
        return new RiskChallengeWriter(riskOperationRepository);
    }
}

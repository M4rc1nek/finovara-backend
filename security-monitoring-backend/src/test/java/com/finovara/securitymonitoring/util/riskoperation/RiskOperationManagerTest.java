package com.finovara.securitymonitoring.util.riskoperation;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.securitymonitoring.riskengine.model.RiskOperation;
import com.finovara.securitymonitoring.riskengine.repository.RiskOperationRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskOperationManagerTest {

    private static final Long OPERATION_ID = 42L;

    @Mock
    private RiskOperationRepository riskOperationRepository;

    @Mock
    private RiskOperation operation;

    @InjectMocks
    private RiskOperationManager manager;

    @Nested
    class GetByIdForUpdateOrThrow {

        @Test
        void shouldReturnOperationWhenIdExists() {
            when(riskOperationRepository.findByIdForUpdate(OPERATION_ID)).thenReturn(Optional.of(operation));

            RiskOperation result = manager.getByIdForUpdateOrThrow(OPERATION_ID);

            assertSame(operation, result);
            verify(riskOperationRepository).findByIdForUpdate(OPERATION_ID);
        }

        @Test
        void shouldThrowExceptionWhenIdDoesNotExist() {
            when(riskOperationRepository.findByIdForUpdate(OPERATION_ID)).thenReturn(Optional.empty());

            RequestedEntityNotFoundException exception = assertThrows(RequestedEntityNotFoundException.class,
                    () -> manager.getByIdForUpdateOrThrow(OPERATION_ID));

            assertEquals("Risk operation not found id=" + OPERATION_ID, exception.getMessage());
            verify(riskOperationRepository).findByIdForUpdate(OPERATION_ID);
        }
    }
}

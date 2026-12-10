package com.finovara.securitymonitoring.riskchallenge.service;

import com.finovara.contracts.exception.notfound.RequestedEntityNotFoundException;
import com.finovara.contracts.user.authorization.dto.ConfirmPasswordDto;
import com.finovara.securitymonitoring.exception.badrequest.InvalidChallengeException;
import com.finovara.securitymonitoring.exception.conflict.RiskOperationStateException;
import com.finovara.securitymonitoring.feignclient.AuthBackendClient;
import com.finovara.securitymonitoring.riskchallenge.dto.ChallengeConfirmationResponse;
import com.finovara.securitymonitoring.riskengine.model.RiskOperation;
import com.finovara.securitymonitoring.riskengine.repository.RiskOperationRepository;
import com.finovara.securitymonitoring.util.email.EmailTemplateService;
import com.finovara.securitymonitoring.util.riskoperation.RiskOperationManager;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.util.ReflectionTestUtils.setField;

@ExtendWith(MockitoExtension.class)
class RiskChallengeServiceTest {

    private static final Long OPERATION_ID = 100L;
    private static final Long USER_ID = 1L;
    private static final String EMAIL = "user@finovara.com";
    private static final String PASSWORD = "secret";

    @Mock
    private RiskOperationRepository riskOperationRepository;
    @Mock
    private RiskOperationManager riskOperationManager;
    @Mock
    private AuthBackendClient authBackendClient;
    @Mock
    private EmailTemplateService emailTemplateService;
    @Mock
    private RiskChallengeWriter riskChallengeWriter;
    @Mock
    private RiskOperation operation;
    @Mock
    private FeignException.Unauthorized unauthorizedException;

    @InjectMocks
    private RiskChallengeService service;

    @BeforeEach
    void setUp() {
        setField(service, "secureCodeExpiresMinutes", 10);
    }

    @Test
    void shouldPersistEmailCodeBeforeSendingEmail() {
        when(operation.getId()).thenReturn(OPERATION_ID);
        when(operation.getUserId()).thenReturn(USER_ID);

        service.generateAndSendEmailCode(operation, EMAIL);

        InOrder inOrder = inOrder(riskChallengeWriter, emailTemplateService);
        inOrder.verify(riskChallengeWriter).saveEmailCode(eq(OPERATION_ID), anyString(), any(LocalDateTime.class));
        inOrder.verify(emailTemplateService).sendEmail(eq(EMAIL), eq("Kod autoryzacyjny Finovara"),
                eq("/email/security-authorization-code.html"), any(Map.class));
        verifyNoInteractions(authBackendClient);
    }

    @Test
    void shouldVerifyPasswordOutsideWriterAndThenPersistConfirmation() {
        when(riskOperationRepository.findById(OPERATION_ID)).thenReturn(Optional.of(operation));
        when(operation.requiresPassword()).thenReturn(true);
        when(operation.getUserId()).thenReturn(USER_ID);
        ChallengeConfirmationResponse expected = new ChallengeConfirmationResponse(OPERATION_ID, true);
        when(riskChallengeWriter.confirmPassword(OPERATION_ID)).thenReturn(expected);

        ChallengeConfirmationResponse actual = service.confirmPassword(OPERATION_ID, PASSWORD);

        assertEquals(expected, actual);
        InOrder inOrder = inOrder(authBackendClient, riskChallengeWriter);
        inOrder.verify(authBackendClient).verifyPassword(USER_ID, new ConfirmPasswordDto(PASSWORD));
        inOrder.verify(riskChallengeWriter).confirmPassword(OPERATION_ID);
    }

    @Test
    void shouldRejectPasswordChallengeBeforeCallingAuthWhenNotRequired() {
        when(riskOperationRepository.findById(OPERATION_ID)).thenReturn(Optional.of(operation));
        when(operation.requiresPassword()).thenReturn(false);

        assertThrows(RiskOperationStateException.class, () -> service.confirmPassword(OPERATION_ID, PASSWORD));

        verifyNoInteractions(authBackendClient, riskChallengeWriter);
    }

    @Test
    void shouldNotPersistConfirmationWhenPasswordIsUnauthorized() {
        when(riskOperationRepository.findById(OPERATION_ID)).thenReturn(Optional.of(operation));
        when(operation.requiresPassword()).thenReturn(true);
        when(operation.getUserId()).thenReturn(USER_ID);
        doThrow(unauthorizedException).when(authBackendClient).verifyPassword(eq(USER_ID), any(ConfirmPasswordDto.class));

        assertThrows(InvalidChallengeException.class, () -> service.confirmPassword(OPERATION_ID, PASSWORD));

        verify(riskChallengeWriter, never()).confirmPassword(OPERATION_ID);
    }

    @Test
    void shouldPropagateAuthBackendFailureOtherThanInvalidCredentials() {
        FeignException.InternalServerError serverError = org.mockito.Mockito.mock(FeignException.InternalServerError.class);
        when(riskOperationRepository.findById(OPERATION_ID)).thenReturn(Optional.of(operation));
        when(operation.requiresPassword()).thenReturn(true);
        when(operation.getUserId()).thenReturn(USER_ID);
        doThrow(serverError).when(authBackendClient).verifyPassword(eq(USER_ID), any(ConfirmPasswordDto.class));

        assertThrows(FeignException.InternalServerError.class, () -> service.confirmPassword(OPERATION_ID, PASSWORD));

        verify(riskChallengeWriter, never()).confirmPassword(OPERATION_ID);
    }

    @Test
    void shouldFailWhenOperationDoesNotExistBeforeCallingAuth() {
        when(riskOperationRepository.findById(OPERATION_ID)).thenReturn(Optional.empty());

        assertThrows(RequestedEntityNotFoundException.class, () -> service.confirmPassword(OPERATION_ID, PASSWORD));

        verifyNoInteractions(authBackendClient, riskChallengeWriter);
    }

    @Test
    void shouldConfirmEmailCodeOnLockedOperation() {
        when(riskOperationManager.getByIdForUpdateOrThrow(OPERATION_ID)).thenReturn(operation);
        when(operation.requiresEmailCode()).thenReturn(true);
        when(operation.getEmailCodeExpiresAt()).thenReturn(LocalDateTime.now().plusMinutes(5));
        when(operation.getEmailCode()).thenReturn("123456");
        when(operation.getId()).thenReturn(OPERATION_ID);
        when(operation.isFullyVerified()).thenReturn(true);

        assertEquals(new ChallengeConfirmationResponse(OPERATION_ID, true), service.confirmEmailCode(OPERATION_ID, "123456"));

        verify(operation).setEmailCodeConfirmed(true);
        verify(riskOperationRepository).save(operation);
        verify(riskChallengeWriter, never()).confirmPassword(OPERATION_ID);
    }

    @Test
    void shouldRejectExpiredEmailCodeWithoutSaving() {
        when(riskOperationManager.getByIdForUpdateOrThrow(OPERATION_ID)).thenReturn(operation);
        when(operation.requiresEmailCode()).thenReturn(true);
        when(operation.getEmailCodeExpiresAt()).thenReturn(LocalDateTime.now().minusSeconds(1));

        assertThrows(InvalidChallengeException.class, () -> service.confirmEmailCode(OPERATION_ID, "123456"));

        verify(operation, never()).getEmailCode();
        verify(riskOperationRepository, never()).save(any(RiskOperation.class));
    }

    @Test
    void shouldRejectWrongEmailCodeWithoutSaving() {
        when(riskOperationManager.getByIdForUpdateOrThrow(OPERATION_ID)).thenReturn(operation);
        when(operation.requiresEmailCode()).thenReturn(true);
        when(operation.getEmailCodeExpiresAt()).thenReturn(LocalDateTime.now().plusMinutes(5));
        when(operation.getEmailCode()).thenReturn("654321");

        assertThrows(InvalidChallengeException.class, () -> service.confirmEmailCode(OPERATION_ID, "123456"));

        verify(riskOperationRepository, never()).save(any(RiskOperation.class));
    }

    @Test
    void shouldGenerateSixDigitCodeAndSetConfiguredExpiry() {
        when(operation.getId()).thenReturn(OPERATION_ID);
        when(operation.getUserId()).thenReturn(USER_ID);

        LocalDateTime before = LocalDateTime.now().plusMinutes(10);
        service.generateAndSendEmailCode(operation, EMAIL);
        LocalDateTime after = LocalDateTime.now().plusMinutes(10);

        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<LocalDateTime> expiry = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(riskChallengeWriter).saveEmailCode(eq(OPERATION_ID), code.capture(), expiry.capture());
        assertTrue(code.getValue().matches("\\d{6}"));
        assertTrue(!expiry.getValue().isBefore(before) && !expiry.getValue().isAfter(after));
    }
}

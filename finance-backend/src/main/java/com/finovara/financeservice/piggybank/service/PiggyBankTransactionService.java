package com.finovara.financeservice.piggybank.service;

import com.finovara.contracts.mainaccount.activity.model.PiggyBankActivityType;
import com.finovara.contracts.mainaccount.activity.model.WalletTransactionReason;
import com.finovara.contracts.securitymonitoring.model.RiskTriggerType;
import com.finovara.contracts.user.authorization.additionalcode.resolver.AdditionalAuthorizationCodeResolver;
import com.finovara.financeservice.feignclient.AuthBackendClient;
import com.finovara.financeservice.riskverification.service.RiskGuardService;
import com.finovara.financeservice.util.transaction.TransactionOrigin;
import com.finovara.financeservice.util.transaction.piggybank.PiggyBankValidator;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class PiggyBankTransactionService {
    private final PiggyBankTransactionWriter piggyBankTransactionWriter;
    private final AuthBackendClient authBackendClient;
    private final AdditionalAuthorizationCodeResolver additionalAuthorizationCodeResolver;
    private final RiskGuardService riskGuardService;

    public void addBalanceToPiggyBank(Long userId, Long piggyBankId, BigDecimal amount, PiggyBankActivityType piggyBankActivityType, String authorizationCode, String sourceEventId,
                                      HttpServletRequest servletRequest, TransactionOrigin origin) {
        PiggyBankValidator.validateAmount(amount);

        if (origin == TransactionOrigin.USER_MANUAL) {
            riskGuardService.guard(userId, RiskTriggerType.PIGGY_BANK, amount, null,
                    authBackendClient.getUserEmail(userId), sourceEventId, servletRequest);
            authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        }

        WalletTransactionReason reason = origin == TransactionOrigin.RECURRING_SYSTEM
                ? WalletTransactionReason.PIGGY_BANK_RECURRING_SAVING
                : WalletTransactionReason.PIGGY_BANK_CONTRIBUTION;
        piggyBankTransactionWriter.addBalance(userId, piggyBankId, amount, piggyBankActivityType, reason);
        log.info("Added funds to piggy bank piggyBankId={} userId={} origin={}", piggyBankId, userId, origin);
    }

    public void withdrawBalanceFromPiggyBank(Long userId, Long piggyBankId, BigDecimal amountPaidOut, String authorizationCode,
                                             String sourceEventId, HttpServletRequest servletRequest) {
        PiggyBankValidator.validateAmount(amountPaidOut);

        authBackendClient.confirmAuthorizationCode(userId, additionalAuthorizationCodeResolver.resolve(authorizationCode));
        riskGuardService.guard(userId, RiskTriggerType.PIGGY_BANK, amountPaidOut, null,
                authBackendClient.getUserEmail(userId), sourceEventId, servletRequest);

        piggyBankTransactionWriter.withdrawBalance(userId, piggyBankId, amountPaidOut);
        log.info("Withdrew funds from piggy bank piggyBankId={} userId={}", piggyBankId, userId);
    }
}
package com.finovara.financeservice.settings.piggybank.autopayments.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AutoPaymentsDto(
        @NotNull
        Boolean isAutomationActive,
        @DecimalMin("0") @DecimalMax("100") BigDecimal percentage,
        String authorizationCode
) {
}

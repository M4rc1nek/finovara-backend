package com.finovara.financeservice.expense.dto;

import java.math.BigDecimal;

public record ExpenseScanData(Long id, BigDecimal amount) {
}

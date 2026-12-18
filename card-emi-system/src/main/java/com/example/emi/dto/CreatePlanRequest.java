package com.example.emi.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CreatePlanRequest(
        @NotNull(message = "accountId is required") Long accountId,
        @NotNull(message = "amount is required")
        @DecimalMin(value = "1000.00", message = "minimum EMI amount is 1000.00") BigDecimal amount,
        @NotNull(message = "tenureMonths is required") Integer tenureMonths) { }

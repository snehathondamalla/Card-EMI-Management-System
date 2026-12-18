package com.example.emi.dto;

import com.example.emi.entity.EmiPlan;
import com.example.emi.entity.PlanStatus;
import java.math.BigDecimal;
import java.util.List;

public record PlanResponse(Long planId, Long accountId, BigDecimal principal, BigDecimal annualRate,
                           int tenureMonths, BigDecimal emiAmount, PlanStatus status,
                           List<InstallmentResponse> installments) {

    public static PlanResponse from(EmiPlan p) {
        return new PlanResponse(p.getId(), p.getAccount().getId(), p.getPrincipal(), p.getAnnualRate(),
                p.getTenureMonths(), p.getEmiAmount(), p.getStatus(),
                p.getInstallments().stream().map(InstallmentResponse::from).toList());
    }
}

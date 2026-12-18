package com.example.emi.dto;

import com.example.emi.entity.InstallmentStatus;
import com.example.emi.entity.Payment;
import com.example.emi.entity.PaymentStatus;
import com.example.emi.entity.PlanStatus;
import java.math.BigDecimal;

public record PaymentResponse(Long paymentId, Long installmentId, int installmentNo, BigDecimal amount,
                              PaymentStatus paymentStatus, InstallmentStatus installmentStatus,
                              PlanStatus planStatus, boolean replayed) {

    public static PaymentResponse from(Payment p, boolean replayed) {
        return new PaymentResponse(p.getId(), p.getInstallment().getId(), p.getInstallment().getInstallmentNo(),
                p.getAmount(), p.getStatus(), p.getInstallment().getStatus(),
                p.getInstallment().getPlan().getStatus(), replayed);
    }
}

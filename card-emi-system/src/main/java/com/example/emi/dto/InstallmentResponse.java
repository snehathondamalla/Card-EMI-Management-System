package com.example.emi.dto;

import com.example.emi.entity.EmiInstallment;
import com.example.emi.entity.InstallmentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record InstallmentResponse(Long installmentId, int installmentNo, LocalDate dueDate,
                                  BigDecimal principalPart, BigDecimal interestPart, BigDecimal amount,
                                  BigDecimal lateFee, InstallmentStatus status) {

    public static InstallmentResponse from(EmiInstallment i) {
        return new InstallmentResponse(i.getId(), i.getInstallmentNo(), i.getDueDate(), i.getPrincipalPart(),
                i.getInterestPart(), i.getAmount(), i.getLateFee(), i.getStatus());
    }
}

package com.example.emi.dto;

import com.example.emi.entity.EmiInstallment;
import com.example.emi.entity.InstallmentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;

public record InstallmentResponse(int installmentNo, LocalDate dueDate, BigDecimal principalPart,
                                  BigDecimal interestPart, BigDecimal amount, InstallmentStatus status) {

    public static InstallmentResponse from(EmiInstallment i) {
        return new InstallmentResponse(i.getInstallmentNo(), i.getDueDate(), i.getPrincipalPart(),
                i.getInterestPart(), i.getAmount(), i.getStatus());
    }
}

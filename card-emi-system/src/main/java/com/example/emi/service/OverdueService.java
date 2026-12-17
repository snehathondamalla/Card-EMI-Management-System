package com.example.emi.service;

import com.example.emi.entity.EmiInstallment;
import com.example.emi.entity.InstallmentStatus;
import com.example.emi.entity.PlanStatus;
import com.example.emi.repository.EmiInstallmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
public class OverdueService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final EmiInstallmentRepository installmentRepository;
    private final BigDecimal lateFeePercent;

    public OverdueService(EmiInstallmentRepository installmentRepository,
                          @Value("${emi.late-fee-percent:2.0}") BigDecimal lateFeePercent) {
        this.installmentRepository = installmentRepository;
        this.lateFeePercent = lateFeePercent;
    }

    /**
     * Marks PENDING instalments with dueDate before {@code asOf} as OVERDUE and applies a one-time late fee.
     * Safe to re-run: only PENDING rows are picked up, so nothing is charged twice.
     * @return number of instalments marked overdue
     */
    @Transactional
    public int markOverdue(LocalDate asOf) {
        List<EmiInstallment> due = installmentRepository
                .findDueForOverdue(InstallmentStatus.PENDING, asOf, PlanStatus.ACTIVE);
        for (EmiInstallment i : due) {
            i.setStatus(InstallmentStatus.OVERDUE);
            i.setLateFee(i.getAmount().multiply(lateFeePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP));
        }
        return due.size();
    }
}

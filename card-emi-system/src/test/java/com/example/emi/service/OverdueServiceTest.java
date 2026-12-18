package com.example.emi.service;

import com.example.emi.entity.EmiInstallment;
import com.example.emi.entity.InstallmentStatus;
import com.example.emi.entity.PlanStatus;
import com.example.emi.repository.EmiInstallmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OverdueServiceTest {

    @Mock EmiInstallmentRepository installmentRepository;
    OverdueService service;
    final LocalDate asOf = LocalDate.of(2027, 3, 1);

    @BeforeEach
    void setUp() {
        service = new OverdueService(installmentRepository, new BigDecimal("2.0"));
    }

    private EmiInstallment installment() {
        return new EmiInstallment(1, LocalDate.of(2027, 2, 1),
                new BigDecimal("1000.00"), new BigDecimal("100.00"), new BigDecimal("1100.00"));
    }

    @Test
    void marksOverdueAndAppliesLateFee() {
        EmiInstallment a = installment();
        EmiInstallment b = installment();
        when(installmentRepository.findDueForOverdue(InstallmentStatus.PENDING, asOf, PlanStatus.ACTIVE))
                .thenReturn(List.of(a, b));

        int count = service.markOverdue(asOf);

        assertEquals(2, count);
        assertEquals(InstallmentStatus.OVERDUE, a.getStatus());
        assertEquals(new BigDecimal("22.00"), a.getLateFee());            // 2% of 1100
        assertEquals(InstallmentStatus.OVERDUE, b.getStatus());
    }

    @Test
    void nothingDueMeansNothingChanged() {
        when(installmentRepository.findDueForOverdue(InstallmentStatus.PENDING, asOf, PlanStatus.ACTIVE))
                .thenReturn(List.of());
        assertEquals(0, service.markOverdue(asOf));
    }
}

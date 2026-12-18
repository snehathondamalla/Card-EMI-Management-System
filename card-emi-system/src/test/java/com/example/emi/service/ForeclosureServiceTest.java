package com.example.emi.service;

import com.example.emi.dto.ForeclosureResponse;
import com.example.emi.entity.*;
import com.example.emi.exception.InvalidStateException;
import com.example.emi.exception.ResourceNotFoundException;
import com.example.emi.repository.EmiPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ForeclosureServiceTest {

    @Mock EmiPlanRepository planRepository;

    ForeclosureService service;
    CardAccount account;
    EmiPlan plan;
    EmiInstallment i1, i2, i3;

    @BeforeEach
    void setUp() {
        service = new ForeclosureService(planRepository, new BigDecimal("3.0"));

        account = new CardAccount(new Customer("Test", "t@example.com"), new BigDecimal("100000.00"));
        account.setAvailableLimit(new BigDecimal("97000.00"));      // 3,000 blocked

        plan = new EmiPlan(account, new BigDecimal("3000.00"), new BigDecimal("14.0"), 3, new BigDecimal("1100.00"));
        ReflectionTestUtils.setField(plan, "id", 5L);

        i1 = inst(1); i2 = inst(2); i3 = inst(3);
        i1.setStatus(InstallmentStatus.PAID);                        // 2 instalments left: principal 1000 each
    }

    private EmiInstallment inst(int no) {
        EmiInstallment i = new EmiInstallment(no, LocalDate.now().plusMonths(no),
                new BigDecimal("1000.00"), new BigDecimal("100.00"), new BigDecimal("1100.00"));
        plan.addInstallment(i);
        return i;
    }

    private void stubPlan() {
        when(planRepository.findWithInstallmentsById(5L)).thenReturn(Optional.of(plan));
    }

    @Test
    void quoteCalculatesTotalWithoutChangingAnything() {
        stubPlan();
        i3.setStatus(InstallmentStatus.OVERDUE);
        i3.setLateFee(new BigDecimal("22.00"));

        ForeclosureResponse q = service.quote(5L);

        assertEquals(new BigDecimal("2000.00"), q.outstandingPrincipal());
        assertEquals(new BigDecimal("60.00"), q.foreclosureCharge());      // 3% of 2000
        assertEquals(new BigDecimal("22.00"), q.lateFees());
        assertEquals(new BigDecimal("2082.00"), q.totalPayable());
        assertEquals(2, q.installmentsAffected());
        assertEquals(PlanStatus.ACTIVE, plan.getStatus());
        assertEquals(InstallmentStatus.PENDING, i2.getStatus());
    }

    @Test
    void forecloseClosesInstallmentsRestoresLimitAndSetsStatus() {
        stubPlan();

        ForeclosureResponse res = service.foreclose(5L);

        assertEquals(PlanStatus.FORECLOSED, plan.getStatus());
        assertEquals(PlanStatus.FORECLOSED, res.planStatus());
        assertEquals(InstallmentStatus.PAID, i1.getStatus());               // untouched
        assertEquals(InstallmentStatus.CANCELLED, i2.getStatus());
        assertEquals(InstallmentStatus.CANCELLED, i3.getStatus());
        assertEquals(new BigDecimal("99000.00"), account.getAvailableLimit());   // 97000 + 2000
        assertEquals(new BigDecimal("2060.00"), res.totalPayable());
    }

    @Test
    void cannotForecloseTwice() {
        stubPlan();
        plan.setStatus(PlanStatus.FORECLOSED);
        assertThrows(InvalidStateException.class, () -> service.foreclose(5L));
    }

    @Test
    void cannotForecloseWhenEverythingIsPaid() {
        stubPlan();
        i2.setStatus(InstallmentStatus.PAID);
        i3.setStatus(InstallmentStatus.PAID);
        assertThrows(InvalidStateException.class, () -> service.foreclose(5L));
    }

    @Test
    void unknownPlanGivesNotFound() {
        when(planRepository.findWithInstallmentsById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.quote(99L));
    }
}

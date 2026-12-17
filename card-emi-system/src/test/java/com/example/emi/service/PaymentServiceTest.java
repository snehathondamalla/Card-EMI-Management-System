package com.example.emi.service;

import com.example.emi.dto.PaymentResponse;
import com.example.emi.entity.*;
import com.example.emi.exception.InvalidPlanRequestException;
import com.example.emi.exception.InvalidStateException;
import com.example.emi.exception.ResourceNotFoundException;
import com.example.emi.repository.EmiInstallmentRepository;
import com.example.emi.repository.PaymentRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock EmiInstallmentRepository installmentRepository;
    @Mock PaymentRepository paymentRepository;

    PaymentService service;
    CardAccount account;
    EmiPlan plan;
    EmiInstallment installment;

    @BeforeEach
    void setUp() {
        service = new PaymentService(installmentRepository, paymentRepository);

        account = new CardAccount(new Customer("Test", "t@example.com"), new BigDecimal("100000.00"));
        account.setAvailableLimit(new BigDecimal("88000.00"));   // 12,000 is blocked by an EMI plan
        ReflectionTestUtils.setField(account, "id", 1L);

        plan = new EmiPlan(account, new BigDecimal("12000.00"), new BigDecimal("14.0"), 6, new BigDecimal("2086.00"));
        ReflectionTestUtils.setField(plan, "id", 5L);

        installment = new EmiInstallment(1, LocalDate.now().plusMonths(1),
                new BigDecimal("1946.00"), new BigDecimal("140.00"), new BigDecimal("2086.00"));
        plan.addInstallment(installment);
        ReflectionTestUtils.setField(installment, "id", 10L);
    }

    private void stubLoadAndNoEarlierUnpaid() {
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(installmentRepository.findWithPlanAndAccountById(10L)).thenReturn(Optional.of(installment));
        when(installmentRepository.existsByPlanIdAndInstallmentNoLessThanAndStatusNot(
                5L, 1, InstallmentStatus.PAID)).thenReturn(false);
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void paysInstallmentAndRestoresLimit() {
        stubLoadAndNoEarlierUnpaid();
        when(installmentRepository.countByPlanIdAndStatusNot(5L, InstallmentStatus.PAID)).thenReturn(5L);

        PaymentResponse res = service.pay(10L, "key-1");

        assertFalse(res.replayed());
        assertEquals(InstallmentStatus.PAID, installment.getStatus());
        assertEquals(PaymentStatus.SUCCESS, res.paymentStatus());
        assertEquals(new BigDecimal("89946.00"), account.getAvailableLimit());   // 88000 + 1946 principal
        assertEquals(PlanStatus.ACTIVE, plan.getStatus());
    }

    @Test
    void closesPlanWhenLastInstallmentPaid() {
        stubLoadAndNoEarlierUnpaid();
        when(installmentRepository.countByPlanIdAndStatusNot(5L, InstallmentStatus.PAID)).thenReturn(0L);

        PaymentResponse res = service.pay(10L, "key-1");

        assertEquals(PlanStatus.CLOSED, plan.getStatus());
        assertEquals(PlanStatus.CLOSED, res.planStatus());
    }

    @Test
    void sameKeyReturnsOriginalResultWithoutPayingAgain() {
        installment.setStatus(InstallmentStatus.PAID);
        Payment previous = new Payment(installment, new BigDecimal("2086.00"), PaymentStatus.SUCCESS, "key-1");
        ReflectionTestUtils.setField(previous, "id", 99L);
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(previous));

        PaymentResponse res = service.pay(10L, "key-1");

        assertTrue(res.replayed());
        assertEquals(99L, res.paymentId());
        verify(paymentRepository, never()).saveAndFlush(any());
        assertEquals(new BigDecimal("88000.00"), account.getAvailableLimit());   // unchanged
    }

    @Test
    void sameKeyForDifferentInstallmentIsRejected() {
        Payment previous = new Payment(installment, new BigDecimal("2086.00"), PaymentStatus.SUCCESS, "key-1");
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(previous));

        assertThrows(InvalidPlanRequestException.class, () -> service.pay(11L, "key-1"));
    }

    @Test
    void rejectsAlreadyPaidInstallment() {
        installment.setStatus(InstallmentStatus.PAID);
        when(paymentRepository.findByIdempotencyKey("key-2")).thenReturn(Optional.empty());
        when(installmentRepository.findWithPlanAndAccountById(10L)).thenReturn(Optional.of(installment));

        assertThrows(InvalidStateException.class, () -> service.pay(10L, "key-2"));
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsPaymentWhenEarlierInstallmentUnpaid() {
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(installmentRepository.findWithPlanAndAccountById(10L)).thenReturn(Optional.of(installment));
        when(installmentRepository.existsByPlanIdAndInstallmentNoLessThanAndStatusNot(
                5L, 1, InstallmentStatus.PAID)).thenReturn(true);

        assertThrows(InvalidStateException.class, () -> service.pay(10L, "key-1"));
    }

    @Test
    void rejectsPaymentWhenPlanNotActive() {
        plan.setStatus(PlanStatus.CLOSED);
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(installmentRepository.findWithPlanAndAccountById(10L)).thenReturn(Optional.of(installment));

        assertThrows(InvalidStateException.class, () -> service.pay(10L, "key-1"));
    }

    @Test
    void failsWhenInstallmentMissing() {
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(installmentRepository.findWithPlanAndAccountById(77L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.pay(77L, "key-1"));
    }

    @Test
    void rejectsBlankOrTooLongKey() {
        assertThrows(InvalidPlanRequestException.class, () -> service.pay(10L, " "));
        assertThrows(InvalidPlanRequestException.class, () -> service.pay(10L, "x".repeat(65)));
    }
}

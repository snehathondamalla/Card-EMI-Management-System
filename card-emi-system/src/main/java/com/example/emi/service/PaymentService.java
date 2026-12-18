package com.example.emi.service;

import com.example.emi.dto.PaymentResponse;
import com.example.emi.entity.*;
import com.example.emi.exception.InvalidPlanRequestException;
import com.example.emi.exception.InvalidStateException;
import com.example.emi.exception.ResourceNotFoundException;
import com.example.emi.repository.EmiInstallmentRepository;
import com.example.emi.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@Service
public class PaymentService {

    private final EmiInstallmentRepository installmentRepository;
    private final PaymentRepository paymentRepository;

    public PaymentService(EmiInstallmentRepository installmentRepository, PaymentRepository paymentRepository) {
        this.installmentRepository = installmentRepository;
        this.paymentRepository = paymentRepository;
    }

    /**
     * Pays one instalment. Safe to retry: the same Idempotency-Key returns the original result
     * instead of charging twice. Everything below commits or rolls back together.
     */
    @Transactional
    public PaymentResponse pay(Long installmentId, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 64) {
            throw new InvalidPlanRequestException("Idempotency-Key must be 1 to 64 characters");
        }

        // 1. Replay check: has this exact request already been processed?
        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Payment previous = existing.get();
            if (!previous.getInstallment().getId().equals(installmentId)) {
                throw new InvalidPlanRequestException("Idempotency-Key was already used for a different instalment");
            }
            return PaymentResponse.from(previous, true);
        }

        // 2. Load and validate state
        EmiInstallment installment = installmentRepository.findWithPlanAndAccountById(installmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Instalment not found: " + installmentId));
        EmiPlan plan = installment.getPlan();

        if (installment.getStatus() == InstallmentStatus.PAID) {
            throw new InvalidStateException("Instalment " + installment.getInstallmentNo() + " is already paid");
        }
        if (plan.getStatus() != PlanStatus.ACTIVE) {
            throw new InvalidStateException("Plan is " + plan.getStatus() + ", payments are not accepted");
        }
        if (installmentRepository.existsByPlanIdAndInstallmentNoLessThanAndStatusNot(
                plan.getId(), installment.getInstallmentNo(), InstallmentStatus.PAID)) {
            throw new InvalidStateException("Earlier instalments must be paid first");
        }

        BigDecimal amountDue = installment.getAmount().add(installment.getLateFee());   // includes late fee

        // 3. Apply the payment: instalment, account limit and plan status change together
        installment.setStatus(InstallmentStatus.PAID);
        installment.setPaidDate(LocalDate.now());

        // Repaying principal frees up the card limit again (never above the credit limit).
        CardAccount account = plan.getAccount();
        BigDecimal restored = account.getAvailableLimit().add(installment.getPrincipalPart());
        account.setAvailableLimit(restored.min(account.getCreditLimit()));

        // Unique idempotency_key: if a parallel request with the same key got here first, this insert
        // fails and the whole transaction rolls back (handled as 409).
        Payment payment = paymentRepository.saveAndFlush(
                new Payment(installment, amountDue, PaymentStatus.SUCCESS, idempotencyKey));

        if (installmentRepository.countByPlanIdAndStatusNot(plan.getId(), InstallmentStatus.PAID) == 0) {
            plan.setStatus(PlanStatus.CLOSED);
        }
        return PaymentResponse.from(payment, false);
    }
}

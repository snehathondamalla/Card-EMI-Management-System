package com.example.emi.service;

import com.example.emi.dto.ForeclosureResponse;
import com.example.emi.entity.*;
import com.example.emi.exception.InvalidStateException;
import com.example.emi.exception.ResourceNotFoundException;
import com.example.emi.repository.EmiPlanRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Early closure of a plan.
 * Total payable = outstanding principal + foreclosure charge (% of outstanding) + unpaid late fees.
 * (Simplification: no interest for the current partial month.)
 */
@Service
public class ForeclosureService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final EmiPlanRepository planRepository;
    private final BigDecimal chargePercent;

    public ForeclosureService(EmiPlanRepository planRepository,
                              @Value("${emi.foreclosure-charge-percent:3.0}") BigDecimal chargePercent) {
        this.planRepository = planRepository;
        this.chargePercent = chargePercent;
    }

    /** Preview only: nothing is changed. */
    @Transactional(readOnly = true)
    public ForeclosureResponse quote(Long planId) {
        EmiPlan plan = loadActivePlan(planId);
        return calculate(plan, unpaid(plan));
    }

    /** Closes every unpaid instalment, frees the card limit and marks the plan FORECLOSED. */
    @Transactional
    public ForeclosureResponse foreclose(Long planId) {
        EmiPlan plan = loadActivePlan(planId);
        List<EmiInstallment> unpaid = unpaid(plan);
        if (unpaid.isEmpty()) {
            throw new InvalidStateException("Nothing left to foreclose: all instalments are paid");
        }
        ForeclosureResponse result = calculate(plan, unpaid);

        unpaid.forEach(i -> i.setStatus(InstallmentStatus.CANCELLED));
        plan.setStatus(PlanStatus.FORECLOSED);

        CardAccount account = plan.getAccount();
        BigDecimal restored = account.getAvailableLimit().add(result.outstandingPrincipal());
        account.setAvailableLimit(restored.min(account.getCreditLimit()));

        return new ForeclosureResponse(result.planId(), result.outstandingPrincipal(), result.foreclosureCharge(),
                result.lateFees(), result.totalPayable(), result.installmentsAffected(), PlanStatus.FORECLOSED);
    }

    private EmiPlan loadActivePlan(Long planId) {
        EmiPlan plan = planRepository.findWithInstallmentsById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("EMI plan not found: " + planId));
        if (plan.getStatus() != PlanStatus.ACTIVE) {
            throw new InvalidStateException("Plan is " + plan.getStatus() + ", it cannot be foreclosed");
        }
        return plan;
    }

    private List<EmiInstallment> unpaid(EmiPlan plan) {
        return plan.getInstallments().stream()
                .filter(i -> i.getStatus() == InstallmentStatus.PENDING || i.getStatus() == InstallmentStatus.OVERDUE)
                .toList();
    }

    private ForeclosureResponse calculate(EmiPlan plan, List<EmiInstallment> unpaid) {
        BigDecimal outstanding = unpaid.stream().map(EmiInstallment::getPrincipalPart)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal lateFees = unpaid.stream().map(EmiInstallment::getLateFee)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal charge = outstanding.multiply(chargePercent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal total = outstanding.add(charge).add(lateFees);
        return new ForeclosureResponse(plan.getId(), outstanding, charge, lateFees, total,
                unpaid.size(), plan.getStatus());
    }
}

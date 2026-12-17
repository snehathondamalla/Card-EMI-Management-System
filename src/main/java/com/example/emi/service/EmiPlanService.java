package com.example.emi.service;

import com.example.emi.dto.CreatePlanRequest;
import com.example.emi.dto.PlanResponse;
import com.example.emi.entity.CardAccount;
import com.example.emi.entity.EmiInstallment;
import com.example.emi.entity.EmiPlan;
import com.example.emi.exception.InsufficientLimitException;
import com.example.emi.exception.InvalidPlanRequestException;
import com.example.emi.exception.ResourceNotFoundException;
import com.example.emi.repository.CardAccountRepository;
import com.example.emi.repository.EmiPlanRepository;
import com.example.emi.util.EmiCalculator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
public class EmiPlanService {

    private static final Set<Integer> ALLOWED_TENURES = Set.of(3, 6, 9, 12, 18, 24);

    private final CardAccountRepository accountRepository;
    private final EmiPlanRepository planRepository;
    private final BigDecimal annualRatePercent;

    // Constructor injection: dependencies are final and easy to mock in tests.
    public EmiPlanService(CardAccountRepository accountRepository,
                          EmiPlanRepository planRepository,
                          @Value("${emi.annual-rate-percent}") BigDecimal annualRatePercent) {
        this.accountRepository = accountRepository;
        this.planRepository = planRepository;
        this.annualRatePercent = annualRatePercent;
    }

    /**
     * Creates the plan, all its instalments and blocks the amount on the account limit
     * in ONE transaction: either everything is saved or nothing is.
     * The account's @Version stops two concurrent requests from both using the same limit.
     */
    @Transactional
    public PlanResponse createPlan(CreatePlanRequest request) {
        if (!ALLOWED_TENURES.contains(request.tenureMonths())) {
            throw new InvalidPlanRequestException("Tenure must be one of " + ALLOWED_TENURES);
        }

        CardAccount account = accountRepository.findById(request.accountId())
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + request.accountId()));

        if (account.getAvailableLimit().compareTo(request.amount()) < 0) {
            throw new InsufficientLimitException("Available limit " + account.getAvailableLimit()
                    + " is less than requested amount " + request.amount());
        }

        BigDecimal emi = EmiCalculator.calculateEmi(request.amount(), annualRatePercent, request.tenureMonths());
        EmiPlan plan = new EmiPlan(account, request.amount(), annualRatePercent, request.tenureMonths(), emi);

        List<EmiCalculator.Row> schedule = EmiCalculator.generateSchedule(
                request.amount(), annualRatePercent, request.tenureMonths(), LocalDate.now().plusMonths(1));
        for (EmiCalculator.Row row : schedule) {
            plan.addInstallment(new EmiInstallment(row.installmentNo(), row.dueDate(),
                    row.principalPart(), row.interestPart(), row.amount()));
        }

        account.setAvailableLimit(account.getAvailableLimit().subtract(request.amount()));
        planRepository.save(plan);   // cascades to the instalments
        return PlanResponse.from(plan);
    }

    @Transactional(readOnly = true)
    public PlanResponse getSchedule(Long planId) {
        EmiPlan plan = planRepository.findWithInstallmentsById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("EMI plan not found: " + planId));
        return PlanResponse.from(plan);
    }
}

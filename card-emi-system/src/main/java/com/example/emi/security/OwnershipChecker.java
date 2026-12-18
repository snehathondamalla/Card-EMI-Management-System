package com.example.emi.security;

import com.example.emi.repository.CardAccountRepository;
import com.example.emi.repository.EmiInstallmentRepository;
import com.example.emi.repository.EmiPlanRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Data-level authorization: a CUSTOMER may only touch their own accounts, plans and instalments.
 * ADMIN may touch everything. Used from @PreAuthorize as @ownership.canAccessPlan(authentication, #id).
 *
 * If the record does not exist we return true so the service can answer 404 (instead of leaking
 * through a different status which records exist).
 */
@Component("ownership")
public class OwnershipChecker {

    private final CardAccountRepository accountRepository;
    private final EmiPlanRepository planRepository;
    private final EmiInstallmentRepository installmentRepository;

    public OwnershipChecker(CardAccountRepository accountRepository, EmiPlanRepository planRepository,
                            EmiInstallmentRepository installmentRepository) {
        this.accountRepository = accountRepository;
        this.planRepository = planRepository;
        this.installmentRepository = installmentRepository;
    }

    public boolean canAccessAccount(Authentication auth, Long accountId) {
        return check(auth, () -> accountRepository.findOwnerCustomerId(accountId));
    }

    public boolean canAccessPlan(Authentication auth, Long planId) {
        return check(auth, () -> planRepository.findOwnerCustomerId(planId));
    }

    public boolean canAccessInstallment(Authentication auth, Long installmentId) {
        return check(auth, () -> installmentRepository.findOwnerCustomerId(installmentId));
    }

    private boolean check(Authentication auth, Supplier<Optional<Long>> ownerLookup) {
        if (auth == null) {
            return false;
        }
        if (isAdmin(auth)) {
            return true;
        }
        Optional<Long> owner = ownerLookup.get();
        if (owner.isEmpty()) {
            return true;   // nothing to protect; the service will return 404
        }
        Long caller = callerCustomerId(auth);
        return caller != null && caller.equals(owner.get());
    }

    private boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private Long callerCustomerId(Authentication auth) {
        if (auth.getPrincipal() instanceof Jwt jwt) {
            Object value = jwt.getClaim("customerId");
            if (value instanceof Number n) {
                return n.longValue();
            }
        }
        return null;
    }
}

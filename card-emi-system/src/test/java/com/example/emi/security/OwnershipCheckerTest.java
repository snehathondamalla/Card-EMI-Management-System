package com.example.emi.security;

import com.example.emi.repository.CardAccountRepository;
import com.example.emi.repository.EmiInstallmentRepository;
import com.example.emi.repository.EmiPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnershipCheckerTest {

    @Mock CardAccountRepository accountRepository;
    @Mock EmiPlanRepository planRepository;
    @Mock EmiInstallmentRepository installmentRepository;

    OwnershipChecker checker;

    @BeforeEach
    void setUp() {
        checker = new OwnershipChecker(accountRepository, planRepository, installmentRepository);
    }

    private Authentication customer(Long customerId) {
        Jwt.Builder jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("user");
        if (customerId != null) {
            jwt.claim("customerId", customerId);
        }
        return new JwtAuthenticationToken(jwt.build(), List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
    }

    private Authentication admin() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("admin").build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    @Test
    void ownerCanAccessOwnPlan() {
        when(planRepository.findOwnerCustomerId(5L)).thenReturn(Optional.of(7L));
        assertTrue(checker.canAccessPlan(customer(7L), 5L));
    }

    @Test
    void otherCustomerIsDenied() {
        when(planRepository.findOwnerCustomerId(5L)).thenReturn(Optional.of(7L));
        assertFalse(checker.canAccessPlan(customer(8L), 5L));
    }

    @Test
    void adminCanAccessAnything() {
        assertTrue(checker.canAccessPlan(admin(), 5L));
        assertTrue(checker.canAccessAccount(admin(), 1L));
        assertTrue(checker.canAccessInstallment(admin(), 9L));
    }

    @Test
    void missingRecordIsLetThroughSoServiceReturns404() {
        when(installmentRepository.findOwnerCustomerId(999L)).thenReturn(Optional.empty());
        assertTrue(checker.canAccessInstallment(customer(7L), 999L));
    }

    @Test
    void tokenWithoutCustomerIdIsDenied() {
        when(accountRepository.findOwnerCustomerId(1L)).thenReturn(Optional.of(7L));
        assertFalse(checker.canAccessAccount(customer(null), 1L));
    }

    @Test
    void ownerChecksWorkForAccountsAndInstallments() {
        when(accountRepository.findOwnerCustomerId(2L)).thenReturn(Optional.of(7L));
        when(installmentRepository.findOwnerCustomerId(3L)).thenReturn(Optional.of(7L));
        assertTrue(checker.canAccessAccount(customer(7L), 2L));
        assertTrue(checker.canAccessInstallment(customer(7L), 3L));
        assertFalse(checker.canAccessInstallment(customer(8L), 3L));
    }
}

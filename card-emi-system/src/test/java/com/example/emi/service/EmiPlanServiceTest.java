package com.example.emi.service;

import com.example.emi.dto.CreatePlanRequest;
import com.example.emi.dto.PlanResponse;
import com.example.emi.entity.CardAccount;
import com.example.emi.entity.Customer;
import com.example.emi.exception.InsufficientLimitException;
import com.example.emi.exception.InvalidPlanRequestException;
import com.example.emi.exception.ResourceNotFoundException;
import com.example.emi.repository.CardAccountRepository;
import com.example.emi.repository.EmiPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmiPlanServiceTest {

    @Mock CardAccountRepository accountRepository;
    @Mock EmiPlanRepository planRepository;

    EmiPlanService service;

    @BeforeEach
    void setUp() {
        service = new EmiPlanService(accountRepository, planRepository, new BigDecimal("14.0"));
    }

    private CardAccount account(String limit) {
        return new CardAccount(new Customer("Test", "t@example.com"), new BigDecimal(limit));
    }

    @Test
    void createsPlanAndBlocksLimit() {
        CardAccount acc = account("100000.00");
        when(accountRepository.findById(1L)).thenReturn(Optional.of(acc));
        when(planRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PlanResponse res = service.createPlan(new CreatePlanRequest(1L, new BigDecimal("12000.00"), 6));

        assertEquals(6, res.installments().size());
        assertEquals(new BigDecimal("88000.00"), acc.getAvailableLimit());
    }

    @Test
    void rejectsWhenLimitIsInsufficient() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(account("5000.00")));

        assertThrows(InsufficientLimitException.class,
                () -> service.createPlan(new CreatePlanRequest(1L, new BigDecimal("12000.00"), 6)));
        verify(planRepository, never()).save(any());
    }

    @Test
    void rejectsUnsupportedTenure() {
        assertThrows(InvalidPlanRequestException.class,
                () -> service.createPlan(new CreatePlanRequest(1L, new BigDecimal("12000.00"), 7)));
    }

    @Test
    void failsWhenAccountMissing() {
        when(accountRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.createPlan(new CreatePlanRequest(99L, new BigDecimal("12000.00"), 6)));
    }
}

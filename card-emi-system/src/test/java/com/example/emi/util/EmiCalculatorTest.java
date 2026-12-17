package com.example.emi.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmiCalculatorTest {

    @Test
    void emiForKnownExample() {
        // 12,000 at 12% p.a. for 6 months -> 2,070.58 (standard reducing-balance result)
        BigDecimal emi = EmiCalculator.calculateEmi(new BigDecimal("12000"), new BigDecimal("12"), 6);
        assertEquals(new BigDecimal("2070.58"), emi);
    }

    @Test
    void zeroInterestSplitsEvenly() {
        BigDecimal emi = EmiCalculator.calculateEmi(new BigDecimal("12000"), BigDecimal.ZERO, 6);
        assertEquals(new BigDecimal("2000.00"), emi);
    }

    @Test
    void scheduleRepaysPrincipalExactlyAndEndsAtZero() {
        List<EmiCalculator.Row> rows = EmiCalculator.generateSchedule(
                new BigDecimal("12000"), new BigDecimal("12"), 6, LocalDate.of(2027, 1, 15));

        assertEquals(6, rows.size());
        BigDecimal principalSum = rows.stream().map(EmiCalculator.Row::principalPart)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, principalSum.compareTo(new BigDecimal("12000")));
        assertEquals(0, rows.get(5).closingBalance().compareTo(BigDecimal.ZERO));
        assertEquals(LocalDate.of(2027, 6, 15), rows.get(5).dueDate());
    }

    @Test
    void interestFallsAsBalanceReduces() {
        List<EmiCalculator.Row> rows = EmiCalculator.generateSchedule(
                new BigDecimal("50000"), new BigDecimal("14"), 12, LocalDate.of(2027, 1, 1));
        assertTrue(rows.get(0).interestPart().compareTo(rows.get(11).interestPart()) > 0);
    }

    @Test
    void invalidTenureRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> EmiCalculator.calculateEmi(new BigDecimal("1000"), new BigDecimal("10"), 0));
    }
}

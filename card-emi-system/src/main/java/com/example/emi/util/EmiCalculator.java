package com.example.emi.util;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Reducing-balance EMI maths. All money is BigDecimal (never double), rounded HALF_UP to 2 places.
 *
 *   EMI = P * r * (1+r)^n / ((1+r)^n - 1),   r = annualRate / 12 / 100
 */
public final class EmiCalculator {

    private static final MathContext MC = new MathContext(20, RoundingMode.HALF_UP);
    private static final BigDecimal MONTHS_X_100 = BigDecimal.valueOf(1200);

    private EmiCalculator() { }

    /** One line of the repayment schedule. */
    public record Row(int installmentNo, LocalDate dueDate, BigDecimal principalPart,
                      BigDecimal interestPart, BigDecimal amount, BigDecimal closingBalance) { }

    public static BigDecimal calculateEmi(BigDecimal principal, BigDecimal annualRatePercent, int months) {
        if (months <= 0) {
            throw new IllegalArgumentException("months must be positive");
        }
        if (annualRatePercent.signum() == 0) {
            return principal.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        }
        BigDecimal r = annualRatePercent.divide(MONTHS_X_100, MC);
        BigDecimal pow = BigDecimal.ONE.add(r).pow(months, MC);
        return principal.multiply(r).multiply(pow)
                .divide(pow.subtract(BigDecimal.ONE), MC)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public static List<Row> generateSchedule(BigDecimal principal, BigDecimal annualRatePercent,
                                             int months, LocalDate firstDueDate) {
        BigDecimal emi = calculateEmi(principal, annualRatePercent, months);
        BigDecimal r = annualRatePercent.divide(MONTHS_X_100, MC);

        List<Row> rows = new ArrayList<>(months);
        BigDecimal balance = principal;

        for (int i = 1; i <= months; i++) {
            BigDecimal interest = balance.multiply(r).setScale(2, RoundingMode.HALF_UP);
            BigDecimal principalPart;
            BigDecimal amount;

            if (i == months) {
                // Last instalment clears whatever is left, absorbing any rounding difference.
                principalPart = balance;
                amount = principalPart.add(interest);
            } else {
                principalPart = emi.subtract(interest);
                amount = emi;
            }
            balance = balance.subtract(principalPart);
            rows.add(new Row(i, firstDueDate.plusMonths(i - 1L), principalPart, interest, amount, balance));
        }
        return rows;
    }
}

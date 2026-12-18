package com.example.emi.report;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Row shapes returned by the report endpoints. */
public final class ReportRows {

    private ReportRows() { }

    public record Overdue(String customerName, long accountId, long planId, int installmentNo,
                          LocalDate dueDate, BigDecimal amount, BigDecimal lateFee, long daysOverdue) { }

    public record Outstanding(long accountId, String customerName, BigDecimal creditLimit,
                              BigDecimal availableLimit, BigDecimal outstandingPrincipal, long unpaidInstallments) { }

    public record MonthlyCollection(int year, int month, long payments, BigDecimal collected,
                                    BigDecimal changeVsPrevious) { }

    public record Defaulter(int rank, String customerName, long overdueCount, BigDecimal overdueAmount) { }
}

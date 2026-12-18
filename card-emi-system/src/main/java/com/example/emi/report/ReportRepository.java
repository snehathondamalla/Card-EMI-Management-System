package com.example.emi.report;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Repository
public class ReportRepository {

    private final JdbcTemplate jdbc;

    public ReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ReportRows.Overdue> overdue(LocalDate asOf) {
        return jdbc.query(ReportQueries.OVERDUE, (rs, n) -> {
            LocalDate due = rs.getObject("due_date", LocalDate.class);
            return new ReportRows.Overdue(rs.getString("customer_name"), rs.getLong("account_id"),
                    rs.getLong("plan_id"), rs.getInt("installment_no"), due,
                    rs.getBigDecimal("amount"), rs.getBigDecimal("late_fee"),
                    Math.max(0, ChronoUnit.DAYS.between(due, asOf)));
        });
    }

    public List<ReportRows.Outstanding> outstanding() {
        return jdbc.query(ReportQueries.OUTSTANDING, (rs, n) -> new ReportRows.Outstanding(
                rs.getLong("account_id"), rs.getString("customer_name"), rs.getBigDecimal("credit_limit"),
                rs.getBigDecimal("available_limit"), rs.getBigDecimal("outstanding_principal"),
                rs.getLong("unpaid_installments")));
    }

    public List<ReportRows.MonthlyCollection> monthlyCollections() {
        return jdbc.query(ReportQueries.MONTHLY_COLLECTIONS, (rs, n) -> new ReportRows.MonthlyCollection(
                rs.getInt("year_no"), rs.getInt("month_no"), rs.getLong("payments"),
                rs.getBigDecimal("collected"), rs.getBigDecimal("change_vs_previous")));
    }

    public List<ReportRows.Defaulter> topDefaulters() {
        return jdbc.query(ReportQueries.TOP_DEFAULTERS, (rs, n) -> new ReportRows.Defaulter(
                rs.getInt("rank_no"), rs.getString("customer_name"), rs.getLong("overdue_count"),
                rs.getBigDecimal("overdue_amount")));
    }
}

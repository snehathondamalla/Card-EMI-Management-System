package com.example.emi.report;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the real report SQL against an in-memory H2 database with a tiny hand-made data set. */
class ReportQueriesTest {

    JdbcTemplate jdbc;
    ReportRepository repository;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                "jdbc:h2:mem:report_test;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds);
        repository = new ReportRepository(jdbc);

        for (String t : List.of("payments", "emi_installments", "emi_plans", "card_accounts", "customers")) {
            jdbc.execute("DROP TABLE IF EXISTS " + t);
        }
        jdbc.execute("CREATE TABLE customers (id BIGINT PRIMARY KEY, name VARCHAR(100))");
        jdbc.execute("CREATE TABLE card_accounts (id BIGINT PRIMARY KEY, customer_id BIGINT, "
                + "credit_limit DECIMAL(15,2), available_limit DECIMAL(15,2))");
        jdbc.execute("CREATE TABLE emi_plans (id BIGINT PRIMARY KEY, account_id BIGINT, status VARCHAR(20))");
        jdbc.execute("CREATE TABLE emi_installments (id BIGINT PRIMARY KEY, plan_id BIGINT, installment_no INT, "
                + "due_date DATE, principal_part DECIMAL(15,2), amount DECIMAL(15,2), late_fee DECIMAL(15,2), "
                + "status VARCHAR(20))");
        jdbc.execute("CREATE TABLE payments (id BIGINT PRIMARY KEY, amount DECIMAL(15,2), status VARCHAR(20), "
                + "created_at TIMESTAMP)");

        jdbc.execute("INSERT INTO customers VALUES (1, 'Alice'), (2, 'Bob')");
        jdbc.execute("INSERT INTO card_accounts VALUES (1, 1, 100000.00, 88000.00), (2, 2, 50000.00, 50000.00)");
        jdbc.execute("INSERT INTO emi_plans VALUES (1, 1, 'ACTIVE')");
        jdbc.execute("INSERT INTO emi_installments VALUES "
                + "(1, 1, 1, DATE '2027-01-01', 1000.00, 1100.00, 0.00,  'PAID'),"
                + "(2, 1, 2, DATE '2027-02-01', 1000.00, 1100.00, 22.00, 'OVERDUE'),"
                + "(3, 1, 3, DATE '2027-03-01', 1000.00, 1100.00, 0.00,  'PENDING')");
        jdbc.execute("INSERT INTO payments VALUES "
                + "(1, 1100.00, 'SUCCESS', TIMESTAMP '2027-01-10 10:00:00'),"
                + "(2,  500.00, 'SUCCESS', TIMESTAMP '2027-01-20 10:00:00'),"
                + "(3, 1100.00, 'SUCCESS', TIMESTAMP '2027-02-05 10:00:00'),"
                + "(4,  999.00, 'FAILED',  TIMESTAMP '2027-02-06 10:00:00')");
    }

    @Test
    void overdueListsOnlyOverdueInstalmentsWithDaysLate() {
        List<ReportRows.Overdue> rows = repository.overdue(LocalDate.of(2027, 2, 11));

        assertEquals(1, rows.size());
        ReportRows.Overdue r = rows.get(0);
        assertEquals("Alice", r.customerName());
        assertEquals(2, r.installmentNo());
        assertEquals(0, new BigDecimal("22.00").compareTo(r.lateFee()));
        assertEquals(10, r.daysOverdue());
    }

    @Test
    void outstandingSumsUnpaidPrincipalAndKeepsAccountsThatOweNothing() {
        List<ReportRows.Outstanding> rows = repository.outstanding();

        assertEquals(2, rows.size());
        assertEquals(1, rows.get(0).accountId());                           // highest outstanding first
        assertEquals(0, new BigDecimal("2000.00").compareTo(rows.get(0).outstandingPrincipal()));
        assertEquals(2, rows.get(0).unpaidInstallments());
        assertEquals(2, rows.get(1).accountId());
        assertEquals(0, BigDecimal.ZERO.compareTo(rows.get(1).outstandingPrincipal()));
        assertEquals(0, rows.get(1).unpaidInstallments());
    }

    @Test
    void monthlyCollectionsIgnoreFailedPaymentsAndShowChange() {
        List<ReportRows.MonthlyCollection> rows = repository.monthlyCollections();

        assertEquals(2, rows.size());
        assertEquals(2027, rows.get(0).year());
        assertEquals(1, rows.get(0).month());
        assertEquals(2, rows.get(0).payments());
        assertEquals(0, new BigDecimal("1600.00").compareTo(rows.get(0).collected()));
        assertNull(rows.get(0).changeVsPrevious());                         // no previous month

        assertEquals(2, rows.get(1).month());
        assertEquals(1, rows.get(1).payments());                            // FAILED payment excluded
        assertEquals(0, new BigDecimal("-500.00").compareTo(rows.get(1).changeVsPrevious()));
    }

    @Test
    void topDefaultersRankedByOverdueAmountIncludingLateFee() {
        List<ReportRows.Defaulter> rows = repository.topDefaulters();

        assertEquals(1, rows.size());
        assertEquals(1, rows.get(0).rank());
        assertEquals("Alice", rows.get(0).customerName());
        assertEquals(1, rows.get(0).overdueCount());
        assertEquals(0, new BigDecimal("1122.00").compareTo(rows.get(0).overdueAmount()));   // 1100 + 22
    }
}

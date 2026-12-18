package com.example.emi.report;

/**
 * Plain SQL for the admin reports (same text lives in sql/reports.sql for practice).
 * Only standard SQL features that work on both MySQL 8 and H2: joins, GROUP BY, LEFT JOIN,
 * subqueries and window functions (LAG, DENSE_RANK).
 */
public final class ReportQueries {

    private ReportQueries() { }

    /** Every overdue instalment with the customer it belongs to. */
    public static final String OVERDUE = """
            SELECT c.name AS customer_name, a.id AS account_id, p.id AS plan_id,
                   i.installment_no, i.due_date, i.amount, i.late_fee
            FROM emi_installments i
            JOIN emi_plans p      ON p.id = i.plan_id
            JOIN card_accounts a  ON a.id = p.account_id
            JOIN customers c      ON c.id = a.customer_id
            WHERE i.status = 'OVERDUE'
            ORDER BY i.due_date, c.name, i.installment_no
            """;

    /** Unpaid principal per card account. LEFT JOINs keep accounts that owe nothing. */
    public static final String OUTSTANDING = """
            SELECT a.id AS account_id, c.name AS customer_name, a.credit_limit, a.available_limit,
                   COALESCE(SUM(i.principal_part), 0) AS outstanding_principal,
                   COUNT(i.id) AS unpaid_installments
            FROM card_accounts a
            JOIN customers c ON c.id = a.customer_id
            LEFT JOIN emi_plans p        ON p.account_id = a.id AND p.status = 'ACTIVE'
            LEFT JOIN emi_installments i ON i.plan_id = p.id AND i.status IN ('PENDING', 'OVERDUE')
            GROUP BY a.id, c.name, a.credit_limit, a.available_limit
            ORDER BY outstanding_principal DESC, a.id
            """;

    /** Money collected per month, with the change from the previous month (LAG window function). */
    public static final String MONTHLY_COLLECTIONS = """
            SELECT m.year_no, m.month_no, m.payments, m.collected,
                   m.collected - LAG(m.collected) OVER (ORDER BY m.year_no, m.month_no) AS change_vs_previous
            FROM (
                SELECT YEAR(created_at) AS year_no, MONTH(created_at) AS month_no,
                       COUNT(*) AS payments, SUM(amount) AS collected
                FROM payments
                WHERE status = 'SUCCESS'
                GROUP BY YEAR(created_at), MONTH(created_at)
            ) m
            ORDER BY m.year_no, m.month_no
            """;

    /** Customers ranked by overdue amount (DENSE_RANK window function over an aggregated subquery). */
    public static final String TOP_DEFAULTERS = """
            SELECT DENSE_RANK() OVER (ORDER BY t.overdue_amount DESC) AS rank_no,
                   t.customer_name, t.overdue_count, t.overdue_amount
            FROM (
                SELECT c.id AS customer_id, c.name AS customer_name,
                       COUNT(i.id) AS overdue_count, SUM(i.amount + i.late_fee) AS overdue_amount
                FROM emi_installments i
                JOIN emi_plans p     ON p.id = i.plan_id
                JOIN card_accounts a ON a.id = p.account_id
                JOIN customers c     ON c.id = a.customer_id
                WHERE i.status = 'OVERDUE'
                GROUP BY c.id, c.name
            ) t
            ORDER BY rank_no, t.customer_name
            """;
}

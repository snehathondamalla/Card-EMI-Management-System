-- The admin report queries (same SQL as ReportQueries.java). Run them in the H2 console or MySQL.
-- Tables: customers, card_accounts, emi_plans, emi_installments, payments

-- 1. Overdue instalments per customer (4 joins)
SELECT c.name AS customer_name, a.id AS account_id, p.id AS plan_id,
       i.installment_no, i.due_date, i.amount, i.late_fee
FROM emi_installments i
JOIN emi_plans p      ON p.id = i.plan_id
JOIN card_accounts a  ON a.id = p.account_id
JOIN customers c      ON c.id = a.customer_id
WHERE i.status = 'OVERDUE'
ORDER BY i.due_date, c.name, i.installment_no;

-- 2. Outstanding principal per account (LEFT JOIN + GROUP BY, keeps accounts that owe nothing)
SELECT a.id AS account_id, c.name AS customer_name, a.credit_limit, a.available_limit,
       COALESCE(SUM(i.principal_part), 0) AS outstanding_principal,
       COUNT(i.id) AS unpaid_installments
FROM card_accounts a
JOIN customers c ON c.id = a.customer_id
LEFT JOIN emi_plans p        ON p.account_id = a.id AND p.status = 'ACTIVE'
LEFT JOIN emi_installments i ON i.plan_id = p.id AND i.status IN ('PENDING', 'OVERDUE')
GROUP BY a.id, c.name, a.credit_limit, a.available_limit
ORDER BY outstanding_principal DESC, a.id;

-- 3. Monthly collections with month-over-month change (LAG window function)
SELECT m.year_no, m.month_no, m.payments, m.collected,
       m.collected - LAG(m.collected) OVER (ORDER BY m.year_no, m.month_no) AS change_vs_previous
FROM (
    SELECT YEAR(created_at) AS year_no, MONTH(created_at) AS month_no,
           COUNT(*) AS payments, SUM(amount) AS collected
    FROM payments
    WHERE status = 'SUCCESS'
    GROUP BY YEAR(created_at), MONTH(created_at)
) m
ORDER BY m.year_no, m.month_no;

-- 4. Customers ranked by overdue amount (DENSE_RANK)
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
ORDER BY rank_no, t.customer_name;

-- ---- Practice: write these yourself, then check against the app data -----------------------
-- a) Customers who have never taken an EMI plan (LEFT JOIN ... IS NULL).
-- b) The 2nd highest instalment amount (DENSE_RANK or LIMIT/OFFSET).
-- c) Top 2 largest instalments per plan (ROW_NUMBER() OVER (PARTITION BY plan_id ...)).
-- d) Running total of payments by date (SUM(...) OVER (ORDER BY created_at)).
-- e) Duplicate Idempotency-Keys (GROUP BY ... HAVING COUNT(*) > 1). The unique constraint means none exist: why?

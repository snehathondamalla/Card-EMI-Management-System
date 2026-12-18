# Card EMI Management System

Backend for converting card purchases into monthly instalments (EMI).
Java 17, Spring Boot 3, Spring Data JPA / Hibernate, MySQL, Maven.

## Status
Phase 1 (done): entities, repositories, EMI schedule generator, plan creation, schedule API,
global exception handling, unit tests.
Phase 2 (done): pay instalment with idempotency key, ordering rules, optimistic locking.
Phase 3 (done): foreclosure (quote + close), overdue job with late fee.
Phase 5 (done): JWT login, roles CUSTOMER/ADMIN, customers can only access their own data.
Next: SQL reports, Docker, CI.

## Run
1. Run `mvn spring-boot:run`. The default `dev` profile uses an in-memory H2 database,
   so MySQL does not need to be installed. It seeds one fictional customer and account
   (id 1, limit 100000.00); the data is cleared when the app stops.
2. Tests: `mvn test`

To use MySQL instead, start MySQL, set `DB_USER` and `DB_PASS` (default: `root`/`root`),
and run `mvn spring-boot:run -Dspring-boot.run.profiles=mysql`. The `emi_db` database
is created automatically.

## APIs (Postman)
Create a plan:
POST http://localhost:8080/emi/plans
{ "accountId": 1, "amount": 12000.00, "tenureMonths": 6 }

View schedule:
GET http://localhost:8080/emi/plans/1/schedule

Pay an instalment (instalment ids start at 1 for the first plan):
POST http://localhost:8080/emi/installments/1/pay
Header: Idempotency-Key: pay-001      (any unique string, max 64 characters)
- First call: 201 Created. Same call again with the same key: 200 OK, replayed=true, nothing charged twice.
- Pay instalment 2 before 1: 409. Pay instalment 1 again with a new key: 409. No header: 400.
- Same key on a different instalment: 422.

Security (all APIs except login now need a token):
POST http://localhost:8080/auth/login   { "username": "customer1", "password": "customer123" }
Then add the header  Authorization: Bearer <accessToken>  to every other request.
Dev users (fictional, dev profile only): admin/admin123 (ADMIN), customer1/customer123 (owns account 1),
customer2/customer123 (owns account 2). /admin/** needs ADMIN.
Expected: no token 401, wrong password 401, another customer's plan 403, customer on /admin 403.

Foreclosure:
GET  http://localhost:8080/emi/plans/1/foreclosure-quote   (preview, changes nothing)
POST http://localhost:8080/emi/plans/1/foreclose           (closes plan, frees limit)

Overdue job (runs daily at 01:00; trigger by hand with a date for testing):
POST http://localhost:8080/admin/jobs/overdue?asOf=2027-03-01
Unpaid instalments due before that date become OVERDUE with a late fee (2% of the amount, once).
Paying an overdue instalment collects amount + late fee.

Error cases to try: tenure 7 (422), amount 500 (400), amount above the limit (422), accountId 99 (404).

## Design notes
- Money uses BigDecimal, HALF_UP, scale 2; the last instalment absorbs rounding differences.
- Plan, instalments and limit deduction happen in one @Transactional method.
- CardAccount has @Version (optimistic locking); a concurrent update returns 409.
- JOIN FETCH on the schedule query avoids the N+1 problem.
- Interest rate comes from `emi.annual-rate-percent` in application.yml.
- Payment: the Idempotency-Key is stored with a UNIQUE constraint, so duplicates are blocked even in a race.
- EmiInstallment also has @Version; two different requests paying the same instalment give 409, not a double payment.
- Paying principal restores the card's available limit; paying the last instalment closes the plan.
- Foreclosure total = outstanding principal + foreclosure charge (3%) + unpaid late fees. Simplification: no part-month interest.
- The overdue job only picks up PENDING rows, so re-running it never charges a late fee twice.
- On several servers the @Scheduled job would run on each; ShedLock (a DB lock) would make it run once.
- If you use MySQL with old data, drop `emi_db` once: the new late_fee column is NOT NULL.
- Login: AuthenticationManager -> DaoAuthenticationProvider -> UserDetailsService, BCrypt hash compare; success returns a signed JWT (HS256) with roles and customerId claims.
- Every other request: the resource-server filter verifies signature and expiry, then roles become ROLE_ authorities.
- Two layers of authorization: URL rules (/admin/** = ADMIN) and @PreAuthorize ownership checks on each endpoint.
- CSRF is disabled because the API is stateless and uses bearer tokens (no cookies).
- The H2 console is open in dev for convenience; remove that rule outside dev. The JWT secret comes from JWT_SECRET (a dev default is used otherwise).

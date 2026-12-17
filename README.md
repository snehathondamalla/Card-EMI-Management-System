# Card EMI Management System

Backend for converting card purchases into monthly instalments (EMI).
Java 17, Spring Boot 3, Spring Data JPA / Hibernate, MySQL, Maven.

## Status
Phase 1 (done): entities, repositories, EMI schedule generator, plan creation, schedule API,
global exception handling, unit tests.
Phase 2 (done): pay instalment with idempotency key, ordering rules, optimistic locking.
Next: foreclosure, overdue scheduler, JWT security, Docker.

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

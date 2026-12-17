# Card EMI Management System

A Spring Boot REST API for converting card purchases into monthly instalments (EMIs), collecting payments, managing overdue instalments, and closing plans early. This is a learning/demo project; it does not connect to a real card processor.

## Technology

- Java 17 and Spring Boot 3.3.5
- Maven
- Spring Web, Spring Data JPA / Hibernate, and Bean Validation
- H2 for local development; MySQL is also supported
- JUnit 5 and Mockito tests

## Project phases

- **Phase 1 — EMI plans:** Customer and card-account entities, plan creation, EMI schedule calculation, schedule retrieval, validation, and API error responses.
- **Phase 2 — Instalment payments:** Sequential payment rules, idempotency keys, payment records, card-limit restoration, and optimistic locking.
- **Phase 3 — Lifecycle management:** Foreclosure quotes and execution, overdue detection, one-time late fees, a scheduled overdue job, and a manual job endpoint for testing.
- **Planned:** Authentication/authorization, reporting, Docker, and CI.

## Phase 3 details

### Payments

`POST /emi/installments/{installmentId}/pay` accepts an `Idempotency-Key` request header and no request body.

- New payments return `201 Created`. Repeating a request with the same key for the same instalment returns the original payment with `200 OK` and `replayed: true`; it does not charge twice.
- A key is limited to 64 characters and cannot be reused for a different instalment.
- Instalments must be paid in order, and payments are accepted only while the plan is active.
- Paying an overdue instalment collects its scheduled amount plus its late fee.
- The instalment status, payment record, plan status, and restored card limit are updated in one transaction. A database uniqueness constraint and optimistic locking protect against duplicate or concurrent payments.
- The card's available limit is restored by the instalment's principal portion, capped at the card's credit limit. The plan closes after all instalments are paid.

### Overdue instalments and late fees

The overdue job finds `PENDING` instalments whose due date is **before** the processing date and whose plan is still active. It marks them `OVERDUE` and applies a one-time fee equal to **2% of the scheduled instalment amount**, rounded to two decimal places. Only pending instalments are selected, so rerunning the job does not add the fee again.

- Automatic schedule: daily at 01:00, configured by `emi.overdue-job-cron`.
- Manual trigger for testing: `POST /admin/jobs/overdue?asOf=2027-03-01`. The `asOf` date is optional; when omitted, the current date is used.
- The endpoint is currently unauthenticated. Add authorization before exposing it outside a trusted local/demo environment.
- In a multi-instance deployment, each application instance would run the scheduled job. Use a distributed lock (for example, ShedLock) before deploying multiple instances.

### Foreclosure

- `GET /emi/plans/{planId}/foreclosure-quote` previews the amount without changing the plan.
- `POST /emi/plans/{planId}/foreclose` closes an active plan with unpaid instalments, marks those instalments `CANCELLED`, and restores their outstanding principal to the card's available limit.
- The quote is calculated as **outstanding principal + 3% foreclosure charge + unpaid late fees**. The charge is configurable with `emi.foreclosure-charge-percent`.
- The current calculation does not add interest for a partial month. A plan that is not active, or has no unpaid instalments, cannot be foreclosed.

## Requirements and running locally

Install a JDK 17 and Maven. Run commands from the Maven project directory (the directory containing `pom.xml`). From the checkout root, enter it first:

```powershell
cd .\card-emi-system
mvn test
mvn spring-boot:run
```

Alternatively, from the checkout root, target the POM explicitly:

```powershell
mvn -f .\card-emi-system\pom.xml test
mvn -f .\card-emi-system\pom.xml spring-boot:run
```

The default `dev` profile uses an in-memory H2 database and seeds a fictional customer and card account when the database is empty. The sample account has ID `1` and a `100000.00` credit limit. H2 data is reset when the application stops. The API listens on `http://localhost:8080`.

To use MySQL instead, start MySQL, set `DB_USER` and `DB_PASS` (defaults are `root` and `root`), then run from the Maven project directory:

```powershell
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

The JDBC URL targets `emi_db` and creates the database if needed. Hibernate uses `ddl-auto: update` for this demo; use a migration tool such as Flyway or Liquibase for production. Existing MySQL schemas may need migration for the `late_fee` column.

## API examples

Examples use the sample account seeded in the `dev` profile.

### Create a plan

```http
POST http://localhost:8080/emi/plans
Content-Type: application/json

{
  "accountId": 1,
  "amount": 12000.00,
  "tenureMonths": 6
}
```

### View its schedule

```http
GET http://localhost:8080/emi/plans/1/schedule
```

Each schedule entry includes the instalment ID, number, due date, principal and interest portions, total amount, late fee, and status.

### Pay the first instalment

```http
POST http://localhost:8080/emi/installments/1/pay
Idempotency-Key: pay-001
```

Use a unique key per payment request. The same key can safely be retried for the same instalment.

### Preview and execute foreclosure

```http
GET  http://localhost:8080/emi/plans/1/foreclosure-quote
POST http://localhost:8080/emi/plans/1/foreclose
```

### Trigger overdue processing manually

```http
POST http://localhost:8080/admin/jobs/overdue?asOf=2027-03-01
```

## Validation and error cases

- Invalid plan values (for example, an unsupported tenure or an amount below the allowed minimum) are rejected.
- A missing `Idempotency-Key` or invalid request header returns `400 Bad Request`.
- A missing plan or instalment returns `404 Not Found`.
- Attempting to pay out of order, pay an already-paid instalment, or mutate an inactive plan returns `409 Conflict`.
- A key reused for a different instalment is rejected.
- Concurrent updates are protected by optimistic locking; requests that conflict must be retried after checking the latest state.

## Configuration and design notes

- `emi.annual-rate-percent` sets the annual interest rate (default `14.0`).
- `emi.foreclosure-charge-percent` sets the foreclosure charge (default `3.0`).
- `emi.late-fee-percent` sets the one-time late-fee rate (default `2.0`).
- `emi.overdue-job-cron` sets the overdue job schedule (default `0 0 1 * * *`).
- Monetary calculations use `BigDecimal`, rounded to two decimal places; the final scheduled instalment absorbs EMI rounding differences.
- Plan creation, schedule generation, and card-limit deduction are transactional. Card accounts and instalments use optimistic locking to detect conflicting updates.
- The payment idempotency key has a database uniqueness constraint to prevent duplicate payment records.
- `JOIN FETCH` is used when loading the payment and foreclosure data needed by the services.
- This project currently has no authentication or authorization. The admin job endpoint and other APIs are for local/demo use until security is added.

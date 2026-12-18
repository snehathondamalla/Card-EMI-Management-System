# Card EMI Management System

Spring Boot backend that lets a bank customer convert a card purchase into monthly instalments (EMI).
It generates the repayment schedule, collects instalments safely (no double charge), handles overdue
instalments and early closure, and exposes admin reports. Built as a learning project to practise
production-style Java backend development. All data is fictional.

## Features
- **EMI plans**: reducing-balance schedule with `BigDecimal` (HALF_UP), last instalment absorbs rounding.
- **Pay instalment**: `Idempotency-Key` header (retry-safe), instalments must be paid in order, optimistic locking.
- **Foreclosure**: quote first, then close early (outstanding principal + 3% charge + late fees).
- **Overdue job**: daily `@Scheduled` job marks overdue instalments and applies a one-time late fee.
- **Security**: login with BCrypt, JWT (HS256), roles `CUSTOMER` / `ADMIN`, customers can only see their own data.
- **Admin SQL reports**: overdue list, outstanding per account, monthly collections (`LAG`), top defaulters (`DENSE_RANK`).
- **Operations**: Actuator health + Kubernetes probes, correlation id on every log line, Swagger UI,
  Docker (multi-stage), docker-compose, Kubernetes manifests, GitHub Actions CI.

## Architecture
```mermaid
flowchart LR
    Client["Client (Postman / Swagger)"] -->|"HTTP + JWT"| Filter["Correlation-Id filter + Spring Security (JWT check)"]
    Filter --> Ctrl["REST controllers (@PreAuthorize ownership checks)"]
    Ctrl --> Svc["Services: plans, payments, foreclosure, overdue"]
    Svc --> Repo["Spring Data JPA / Hibernate"]
    Ctrl --> Rep["Report repository (JdbcTemplate, plain SQL)"]
    Repo --> DB[("MySQL (Docker/prod) or H2 (dev)")]
    Rep --> DB
    Job["@Scheduled overdue job"] --> Svc
```

```mermaid
erDiagram
    CUSTOMERS ||--o{ CARD_ACCOUNTS : owns
    CUSTOMERS ||--o{ APP_USERS : "logs in as"
    CARD_ACCOUNTS ||--o{ EMI_PLANS : has
    EMI_PLANS ||--o{ EMI_INSTALLMENTS : "split into"
    EMI_INSTALLMENTS ||--o{ PAYMENTS : "paid by"
```

## Tech stack
Java 17, Spring Boot 3.3, Spring Web, Spring Data JPA / Hibernate, Spring Security (OAuth2 resource server, JWT),
MySQL 8 / H2, Maven, JUnit 5, Mockito, springdoc (Swagger), Actuator, Docker, Kubernetes, GitHub Actions.

## Run it
All commands run from the folder that contains `pom.xml` (`cd card-emi-system`).

| Way | Command | Notes |
|---|---|---|
| Quickest (no database to install) | `mvn spring-boot:run` | In-memory H2, demo data is created at start, resets on restart |
| MySQL on your PC | `mvn spring-boot:run "-Dspring-boot.run.profiles=seed"` | Needs MySQL on localhost:3306 (user/password `root`/`root`, or set `DB_USER` / `DB_PASS`) |
| Docker (app + MySQL) | `docker compose up --build` | Then open http://localhost:8080 |
| Kubernetes | see `card-emi-system/k8s/README.md` | minikube example |

- Swagger UI: http://localhost:8080/swagger-ui.html (use **Authorize** and paste a token from `/auth/login`)
- Health: http://localhost:8080/actuator/health
- H2 console (dev only): http://localhost:8080/h2-console, JDBC URL `jdbc:h2:mem:emi_db`, user `sa`

### Demo logins (fictional data, dev / seed profiles only)
| User | Password | Role | Owns |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | everything |
| `customer1` | `customer123` | CUSTOMER | account 1 (limit 100000) |
| `customer2` | `customer123` | CUSTOMER | account 2 (limit 50000) |

## API
| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/auth/login` | public | Get a JWT |
| POST | `/emi/plans` | owner / admin | Create a plan and its schedule |
| GET | `/emi/plans/{id}/schedule` | owner / admin | View the schedule |
| POST | `/emi/installments/{id}/pay` | owner / admin | Pay an instalment (`Idempotency-Key` header required) |
| GET | `/emi/plans/{id}/foreclosure-quote` | owner / admin | Preview early-closure amount |
| POST | `/emi/plans/{id}/foreclose` | owner / admin | Close the plan early |
| POST | `/admin/jobs/overdue?asOf=YYYY-MM-DD` | admin | Run the overdue job now |
| GET | `/admin/reports/overdue` | admin | Overdue instalments |
| GET | `/admin/reports/outstanding` | admin | Outstanding principal per account |
| GET | `/admin/reports/monthly-collections` | admin | Collections per month with change |
| GET | `/admin/reports/top-defaulters` | admin | Customers ranked by overdue amount |

Error codes: 400 validation, 401 no or bad token, 403 not your data, 404 not found,
409 state conflict (already paid, wrong order, concurrent update), 422 business rule (limit, tenure).
A Postman collection is in `card-emi-system/docs/`.

## Design decisions
- **Money**: `BigDecimal` with scale 2 and HALF_UP, never `double`.
- **No double charge**: unique `idempotency_key` in the database plus an application check that replays the original result.
- **Concurrency**: `@Version` on accounts and instalments (optimistic locking). Conflicts return 409 instead of silently overwriting.
- **Transactions**: plan creation and payment each run in one `@Transactional` method, so partial changes never remain.
- **N+1**: schedule loading uses `JOIN FETCH`.
- **Security**: stateless JWT; CSRF disabled because there are no cookies; URL rules for admin and `@PreAuthorize` ownership checks for data.
- **Reports**: plain SQL (joins, `GROUP BY`, window functions) through `JdbcTemplate`, tested against H2.
- **Scheduler**: only PENDING rows are processed, so re-running never charges a late fee twice.

## Tests
`mvn verify` runs 42 tests: calculator maths, service rules (Mockito), JWT and ownership logic, the report SQL on H2,
the correlation-id filter, and one end-to-end integration test (real security, JWTs and database).

## Known limits and next steps
- Payments are simulated: no bank or payment gateway call.
- The overdue job would run on every instance if scaled out: add ShedLock.
- JWT access tokens cannot be revoked before expiry; no refresh tokens yet.
- Schema comes from Hibernate `ddl-auto: update`: use Flyway or Liquibase for real systems.
- Not built (yet): Kafka events, Redis caching, Terraform.

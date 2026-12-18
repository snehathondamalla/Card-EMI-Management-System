# Card EMI Management System

[![CI](https://github.com/snehathondamalla/Card-EMI-Management-System/actions/workflows/ci.yml/badge.svg)](https://github.com/snehathondamalla/Card-EMI-Management-System/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-blue)
![Spring Boot 3](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen)

A Spring Boot backend that lets a bank customer convert a card purchase into monthly instalments (EMI).
It builds the repayment schedule, collects instalments without ever charging twice, handles overdue
instalments and early closure, and gives admins SQL reports. Built as a learning project to practise
production-style Java backend development. **All data is fictional.**

Built by [Your Name].

## Try it in 2 minutes
```bash
git clone https://github.com/snehathondamalla/Card-EMI-Management-System.git
cd Card-EMI-Management-System/card-emi-system
mvn spring-boot:run            # needs Java 17 and Maven. No database to install (in-memory H2)
# or, with Docker:  docker compose up --build
```
Then open **http://localhost:8080/swagger-ui.html**:
1. `POST /auth/login` with `{"username":"customer1","password":"customer123"}` and copy the `accessToken`.
2. Click **Authorize**, paste the token.
3. `POST /emi/plans` with `{"accountId":1,"amount":12000,"tenureMonths":6}`.
4. `POST /emi/installments/{id}/pay` twice with the same `Idempotency-Key`: the second call returns `replayed: true` and nothing is charged again.

<!-- Add screenshots here after saving images in card-emi-system/docs/images/ :
![Swagger UI](card-emi-system/docs/images/swagger.png)
![Payment replay](card-emi-system/docs/images/replay.png)
-->
## Screenshots
![Authorize_Token](card-emi-system/docs/images/Authorize_Token.png)
![BUILD_SUCCESS](card-emi-system/docs/images/BUILD_SUCCESS.png)
![Cust2UsingCust1DataError](card-emi-system/docs/images/Cust2UsingCust1DataError.png)
![EMI_PLAN](card-emi-system/docs/images/EMI_PLAN.png)
![First_Payment](card-emi-system/docs/images/First_Payment.png)
![GIT_CI](card-emi-system/docs/images/GIT_CI.png)
![GITHubRepo](card-emi-system/docs/images/GITHubRepo.png)
![Retry_SamePayment](card-emi-system/docs/images/Retry_SamePayment.png)
![Started_EmiApplication](card-emi-system/docs/images/Started_EmiApplication.png) 

### Demo logins (fictional, dev and seed profiles only)
| User | Password | Role | Owns |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | everything |
| `customer1` | `customer123` | CUSTOMER | account 1 (limit 100000) |
| `customer2` | `customer123` | CUSTOMER | account 2 (limit 50000) |

## Features
- **EMI plans**: reducing-balance schedule using `BigDecimal` (HALF_UP); the last instalment absorbs rounding.
- **Pay instalment**: `Idempotency-Key` header makes retries safe; instalments must be paid in order; optimistic locking stops concurrent double payment.
- **Foreclosure**: quote first, then close early (outstanding principal + 3% charge + unpaid late fees).
- **Overdue job**: a daily `@Scheduled` job marks overdue instalments and adds a one-time late fee.
- **Security**: BCrypt login, JWT (HS256), roles `CUSTOMER` / `ADMIN`, and customers can only access their own data.
- **Admin SQL reports**: overdue list, outstanding per account, monthly collections (`LAG`), top defaulters (`DENSE_RANK`).
- **Operations**: Actuator health and Kubernetes probes, correlation id in every log line, Swagger UI, multi-stage Docker image, docker-compose, Kubernetes manifests, GitHub Actions CI.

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

## Run options
Run all commands from the folder that contains `pom.xml` (`card-emi-system/`).

| Way | Command | Notes |
|---|---|---|
| Quickest | `mvn spring-boot:run` | In-memory H2, demo data created at start, resets on restart |
| MySQL on your PC | `mvn spring-boot:run "-Dspring-boot.run.profiles=seed"` | MySQL on localhost:3306, user and password `root` (or set `DB_USER` / `DB_PASS`) |
| Docker (app + MySQL) | `docker compose up --build` | Then open http://localhost:8080 |
| Kubernetes | see `card-emi-system/k8s/README.md` | minikube example |

Other URLs: health `http://localhost:8080/actuator/health`, H2 console (dev only) `http://localhost:8080/h2-console`
(JDBC URL `jdbc:h2:mem:emi_db`, user `sa`).

## API
| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/auth/login` | public | Get a JWT |
| POST | `/emi/plans` | owner / admin | Create a plan and its schedule |
| GET | `/emi/plans/{id}/schedule` | owner / admin | View the schedule |
| POST | `/emi/installments/{id}/pay` | owner / admin | Pay an instalment (`Idempotency-Key` header required) |
| GET | `/emi/plans/{id}/foreclosure-quote` | owner / admin | Preview the early-closure amount |
| POST | `/emi/plans/{id}/foreclose` | owner / admin | Close the plan early |
| POST | `/admin/jobs/overdue?asOf=YYYY-MM-DD` | admin | Run the overdue job now |
| GET | `/admin/reports/overdue` | admin | Overdue instalments |
| GET | `/admin/reports/outstanding` | admin | Outstanding principal per account |
| GET | `/admin/reports/monthly-collections` | admin | Collections per month with change |
| GET | `/admin/reports/top-defaulters` | admin | Customers ranked by overdue amount |

Status codes: 400 validation, 401 missing or bad token, 403 not your data, 404 not found,
409 state conflict (already paid, wrong order, concurrent update), 422 business rule (limit, tenure).
A Postman collection is in `card-emi-system/docs/`, and the report SQL is in `card-emi-system/sql/reports.sql`.

## Design decisions
- **Money** is `BigDecimal`, scale 2, HALF_UP, never `double`.
- **No double charge**: a UNIQUE `idempotency_key` in the database plus an application check that replays the original result.
- **Concurrency**: `@Version` on accounts and instalments (optimistic locking); conflicts return 409 instead of silently overwriting.
- **Transactions**: plan creation and payment each run in one `@Transactional` method, so partial changes never remain.
- **N+1**: the schedule query uses `JOIN FETCH`.
- **Security**: stateless JWT; CSRF disabled because there are no cookies; URL rules for admin and `@PreAuthorize` ownership checks for data.
- **Reports**: plain SQL (joins, `GROUP BY`, window functions) through `JdbcTemplate`, tested against H2.
- **Scheduler**: only PENDING rows are processed, so re-running never charges a late fee twice.

## Tests
`mvn verify` runs 42 tests: calculator maths, service rules (Mockito), JWT and ownership logic, the report SQL on H2,
the correlation-id filter, and one end-to-end integration test with real security, JWTs and database.
The same command runs in GitHub Actions on every push.

## Known limits and next steps
- Payments are simulated: there is no bank or payment-gateway call.
- The overdue job would run on every instance if scaled out; ShedLock (a database lock) would fix that.
- Access tokens cannot be revoked before they expire, and there are no refresh tokens yet.
- The schema comes from Hibernate `ddl-auto: update`; Flyway or Liquibase would be used in a real system.
- Not built yet: Kafka events, Redis caching, Terraform.

## Project layout
```
.github/workflows/ci.yml     CI pipeline
card-emi-system/             the Spring Boot project (pom.xml, Dockerfile, docker-compose.yml)
  src/main/java/...          controllers, services, entities, security, reports
  src/test/java/...          unit and integration tests
  k8s/                       Kubernetes manifests
  sql/reports.sql            report queries and practice questions
  docs/                      Postman collection, interview notes
```

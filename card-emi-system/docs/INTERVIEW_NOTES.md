# Interview notes for this project

Edit this so it matches what YOU did and can explain. Only claim what you can defend in detail.

## 2-minute walkthrough
"This is a Card EMI Management System in Java 17 and Spring Boot. A customer converts a card purchase into
monthly instalments. The app generates a reducing-balance schedule with BigDecimal, lets the customer pay
instalments through an idempotent API so a retry never double-charges, supports foreclosure, and has a
scheduled job that marks overdue instalments and adds a late fee. APIs are secured with JWT and roles, and a
customer can only see their own data. Data is in MySQL through JPA and Hibernate, there are admin SQL reports,
and it runs in Docker with a GitHub Actions pipeline. I wrote unit tests with Mockito and an end-to-end
integration test."

Flow to draw: Client -> Spring Security (JWT) -> controller (ownership check) -> service (@Transactional) -> JPA -> MySQL.

## Questions this project lets you answer
| Question | Your answer from this project |
|---|---|
| Why BigDecimal? | Binary floating point cannot represent 0.1 exactly; money needs exact decimals and an explicit rounding mode (HALF_UP). |
| How do you stop a double charge? | `Idempotency-Key` header stored with a UNIQUE constraint. Same key returns the original result (200, replayed=true). The constraint is the last guard when two identical requests arrive together. |
| Optimistic vs pessimistic locking? | `@Version`: no DB lock held, conflict detected at update time and returned as 409. Good when conflicts are rare. Pessimistic (`SELECT ... FOR UPDATE`) suits hot rows with frequent conflicts but holds locks and risks deadlocks. |
| What does @Transactional give you here? | Instalment update, limit restore and payment record commit or roll back together. Pitfalls: self-invocation skips the proxy, only unchecked exceptions roll back by default. |
| N+1 problem? | Loading a plan then each instalment lazily = 1 + N queries. Fixed with `JOIN FETCH` in the schedule query. |
| How does login and JWT work? | AuthenticationManager -> DaoAuthenticationProvider -> UserDetailsService, BCrypt hash compare, then a signed HS256 JWT with roles and customerId. Each request: signature and expiry are verified, roles become ROLE_ authorities. |
| 401 vs 403? | 401 = not authenticated (no or bad token). 403 = authenticated but not allowed (someone else's plan, or not admin). |
| Why is CSRF disabled? | Stateless API with bearer tokens in a header: browsers do not attach it automatically, so the cookie-based attack does not apply. |
| How do you stop customers reading each other's data? | `@PreAuthorize("@ownership.canAccessPlan(authentication, #id)")` compares the token's customerId with the plan's owner. Admin bypasses. |
| Weak points of your JWT setup? | Shared secret (HS256), no revocation or refresh tokens. Production: external IdP (Keycloak/Okta), asymmetric keys (JWKS), short expiry, deny-list. |
| Scheduler on many servers? | Each instance would run it. Add ShedLock (DB lock) so one runs. The job is already safe to re-run because it only touches PENDING rows. |
| Window functions? | `LAG` for month-over-month change, `DENSE_RANK` for ranking defaulters. See `sql/reports.sql`. |
| Docker choices? | Multi-stage build (JDK only in build stage), small JRE image, non-root user, config through environment variables. |
| Kubernetes pieces? | Deployment, Service, ConfigMap/Secret, liveness and readiness probes (`/actuator/health/...`), resource requests/limits, rolling update, HPA. |
| CI pipeline? | GitHub Actions: checkout, Java 17, `mvn verify` (all tests), then Docker image build. |
| What would you improve? | Real payment gateway, Flyway migrations, ShedLock, refresh tokens, Kafka events on payment and overdue, Redis for idempotency keys, Terraform for infrastructure. |

## Honest scope (say this if asked what you built)
Built: everything in the README features list. Not built: Kafka, Redis, Terraform. For those, explain how you
would add them (for example publish an `EmiPaid` event after commit, ideally via an outbox table).

## Be ready to show
1. Swagger UI: log in, authorize, create a plan, pay twice with the same key.
2. A 403 when customer2 opens customer1's plan.
3. `sql/reports.sql` and one query explained line by line.
4. The `PaymentService.pay` method: replay check, state checks, one transaction.

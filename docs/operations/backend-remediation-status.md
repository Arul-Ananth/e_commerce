# Backend Remediation Status

Date: 2026-07-05

## Implemented
1. Security
- JWT fallback secret removed; runtime now requires `APP_JWT_SECRET`.
- Login and JWT request auth reject disabled and flagged users.
- User mutation logic is centralized with manager guardrails.
- Upload handling is hardened with MIME, signature, size, and path validation.
- User responses avoid leaking sensitive persistence data.

2. API and Module Boundaries
- DTO-based contracts are used in controllers.
- Product routes are normalized under `/api/v1/products`.
- Cross-module service access is preferred over direct repository leakage.
- Namespace is aligned under `com.ecommerce.platform`.

3. Data Model and Concurrency
- Monetary and percentage values use `BigDecimal` and `DECIMAL`.
- Pagination is used for growth-prone product, review, and user endpoints.
- Optimistic locking exists on cart aggregates.
- Checkout and payment persistence tables are present in the current schema baseline.

4. Payment Architecture
- Checkout uses provider-neutral payment contracts under `payment.core`.
- Stripe and Razorpay integrations are split into provider-specific packages.
- Webhook handling is gateway-aware through `/api/v1/payments/webhook/{gateway}`.

## Operational Notes
- Versioned runtime migration tooling is intentionally disabled for now.
- Default runtime schema handling uses `spring.jpa.hibernate.ddl-auto=validate`.
- Schema changes must be reflected in `DatabaseInit.sql`, `DatabaseUpgrade.sql`, and the DB change log.

## Validation Snapshot
- The backend targets Spring Boot 4.1 and Java 25.
- `mvn test` passes all 23 unit and architecture tests on Java 25.
- Maven Failsafe discovers all 8 `*IT` integration-test classes during `mvn verify`.
- Full integration execution requires Docker; the latest local verification reached all 8 classes but could not start MySQL because Docker was unavailable.
- The packaged Boot 4.1 application starts successfully against the local MySQL 8.4 schema. Redis was unavailable during that smoke check, so Actuator correctly reported an unhealthy dependency.
- Frontend route, auth, and API usage behavior are now documented under `docs/frontend/`.

## Deferred TODOs
- **Prometheus + Grafana monitoring**: Add a Prometheus + Grafana setup for time-series dashboards and alerting on `/actuator/prometheus` metrics.
- **RFC 9457 `ProblemDetail` migration**: Currently `GlobalExceptionHandler` returns the custom `ApiError` record to preserve frontend compatibility (`extractApiErrorMessage` reads `error.response.data.message`). Migrate to Spring Boot 4's native `ProblemDetail` (`ResponseEntityExceptionHandler`) together with a coordinated frontend update when ready.
- **Phase 3 modernization (deferred)**:
  - Migrate remaining raw `@Value` properties (`JwtService`, `SecurityConfig`, `RedisCacheConfig`, `StaticResourceConfig`, `ImageUploadController`, `PaymentServiceResolver`, `CheckoutService`) to `@Validated @ConfigurationProperties` records.
  - Add `@Max` quantity bounds, `@Size`/`@Digits`/`List<@NotBlank String>` request validations, and `@Positive` path variable checks.
  - Adopt Java 25 `switch` expressions, `Locale.ROOT` case conversions, single-division `BigDecimal` math, and injectable `Clock`.
  - Publish domain events (`ProductDeletedEvent`, `PaymentSucceededEvent`) via `@TransactionalEventListener(phase = AFTER_COMMIT)` to decouple cross-module cache eviction and post-payment cart cleanup.
  - Schema-level entity hardening (`@Version` on `Product`/`User`, explicit `@Table`/`@Column` and `userId` on `Review`) alongside `DatabaseInit.sql` / `DatabaseUpgrade.sql` updates.

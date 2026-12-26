# Testing Report — CODETHON LIBRA

## 1. Backend Tests (JUnit 5 + MockMvc + Spring Boot Test + H2 MySQL-mode + Flyway)
Command:
```powershell
backend\mvnw.cmd -f backend\pom.xml test
```
Result: **`Tests run: 10, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS` (28.56s)**

Test suites executed:
1. `DigitalLibraryBackendApplicationTests` — Spring context, Flyway `V1` + `V2`, Hibernate `ddl-auto=validate`.
2. `AdminBootstrapRunnerTest` — Idempotent creation, BCrypt hashing, `mustChangePassword=true`, fail-fast on missing env vars.
3. `SecurityMockMvcTest` — Public `/health` & `/v3/api-docs`, 401 on unauthenticated private APIs, 200 on Member OPAC (10/page, 100 titles), 403 on Member hitting `/admin/**` & `/librarian/**`, 401 on invalid Cashfree webhook signature.
4. `LibraEndToEndWorkflowTest` — Flyway 100 books / 255 copies / 8 new arrivals, registration → pending → activation → 8h JWT login, Student 3-book limit, exact ₹100 permitted vs ₹102 blocked, override request → Admin approval → issue consumes override, book deletion blocked while on loan, 1-time renewal, FIFO queue ordering, 2-day hold assignment, anytime cancellation advancing queue, scheduled hold expiry releasing copy, unconfigured Cashfree refusal, HMAC-SHA256 webhook rejection, partial & full desk payment FIFO allocation + receipt numbers, No-Dues clearance, Lost copy without invented charge.

*Defect caught & resolved during testing:* `ReservationService` now truncates `requestedAt` to seconds and calls `saveAndFlush()` so FIFO queue position equality matches MySQL 8 / H2 `DATETIME` precision.

## 2. Frontend Build & Unit Tests
- `npm --prefix frontend run build`: **`BUILD SUCCESS`** (`468 modules transformed`, `4.93s`, **0 errors, 0 warnings**).
- `npm --prefix frontend run test` (Vitest `3.2.7` + Vue Test Utils `2.6.0` + jsdom): **`Test Files 1 passed (1) | Tests 6 passed (6)`** (`7.00s`).
- Headless Edge smoke check (built `dist/`): `bgLight: rgb(244, 247, 246)`, auth guard redirected unauthenticated `/member/dashboard` → `/login`, Dark theme persisted across reload (`libraDark`), `consoleErrors: []`, `pageErrors: []`.

## 3. Environment Limitations (Transparently Disclosed)
- **Live MySQL 8:** Not installed in this environment; Flyway migrations were executed and validated against H2 `2.3.232` in `MODE=MySQL`.
- **Docker Compose:** Docker daemon not installed in this environment; manifests were created cleanly and must be validated with `docker compose config` / `up --build` on a Docker host.
- **Live Cashfree Gateway:** No sandbox/production credentials provided; HTTP order creation, verification, and HMAC-SHA256 webhook verification are implemented and fail closed when unconfigured.

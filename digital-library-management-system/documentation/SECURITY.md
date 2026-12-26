# Security Architecture — CODETHON LIBRA

## Controls Implemented
- **Password Hashing:** `BCryptPasswordEncoder` (strength `12`); plaintext passwords are never logged or stored.
- **Authentication:** Stateless JWT (`jjwt 0.13.0`, HS256, issuer `codethon-libra`, **8-hour** expiry).
- **Authorization:** Endpoint-level (`SecurityConfig`) AND method-level (`@PreAuthorize`) RBAC enforcing `ROLE_MEMBER`, `ROLE_LIBRARIAN`, and `ROLE_ADMIN`. Members can only view/renew/cancel/pay their own resources.
- **Initial Admin Bootstrap:** Environment-variable-driven (`AdminBootstrapRunner`), disabled by default, idempotent, fails fast if misconfigured, forces `mustChangePassword = true`. No public Admin registration endpoint.
- **No Password Hash Exposure:** All responses serialize through Java record DTOs.
- **Cashfree Payment Safety:** Secret keys never leave the backend. Webhooks verify `x-webhook-signature` via HMAC-SHA256 (`timestamp + rawBody`) with constant-time comparison and idempotent `payment_events.event_id`.
- **SQL Injection Protection:** Spring Data JPA / parameterized JPQL queries throughout.
- **CORS:** Restricted to configured origins (`CORS_ALLOWED_ORIGINS`).
- **Audit Logging:** `audit_logs` records bootstrap, registration, activation, policy updates, issue/return/lost-damaged, payments, and override decisions.
- **Secrets Management:** `.env` excluded via `.gitignore`; `.env.example` contains placeholders only.

## Production Hardening Checklist
- Rotate `JWT_SECRET` using at least 256 bits of CSPRNG entropy.
- Disable `springdoc.api-docs.enabled=false` and `springdoc.swagger-ui.enabled=false` if public API docs are unwanted in production.
- Terminate TLS/HTTPS in front of Nginx / reverse proxy.
- Use `CASHFREE_BASE_URL=https://api.cashfree.com/pg` with production credentials only after sandbox end-to-end validation.

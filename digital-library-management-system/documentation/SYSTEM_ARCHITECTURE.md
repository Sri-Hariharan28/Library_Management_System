# System Architecture — CODETHON LIBRA

## High-Level Layers
```
[Vue 3 + Vuetify 3 SPA (Vite)]
      │  Axios REST (/api/v1) + Bearer JWT (8h)
      ▼
[Spring Boot 3.5.16 Security Filter Chain (Stateless)]
      │  @PreAuthorize RBAC (MEMBER / LIBRARIAN / ADMIN)
      ▼
[Controllers -> Services (@Transactional) -> Repositories (JPA)]
      │                                     │
      ▼                                     ▼
[MySQL 8 (Flyway V1/V2)]          [Cashfree PG Orders API + Webhooks]
```

## Technology Decisions
- **Frontend language:** JavaScript consistently (matching the initial Vite scaffold and keeping student maintenance straightforward).
- **Schema ownership:** Flyway SQL migrations (`ddl-auto=validate`).
- **Concurrency safety:** Pessimistic write locks (`PESSIMISTIC_WRITE`) on `book_copies` (issue/return/lost-damaged) and `payments` (gateway verification/webhook), plus a database-level `UNIQUE` constraint on `loans.active_copy_lock`.
- **Scheduling:** `@Scheduled` job (`ReservationService.expireOverdueHolds`) automatically expires overdue 2-day `HELD` reservations and advances the FIFO queue or releases copies to `AVAILABLE`.
- **Monetary math:** `BigDecimal` exclusively (`DECIMAL(10,2)` in SQL).
- **External integrations:** Cashfree PG Orders API via Java 21 `HttpClient` + HMAC-SHA256 webhook verification (constant-time `MessageDigest.isEqual`).

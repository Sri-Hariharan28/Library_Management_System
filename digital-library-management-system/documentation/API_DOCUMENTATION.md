# API Documentation — CODETHON LIBRA (`/api/v1`)

Interactive OpenAPI / Swagger UI is served at **`/swagger-ui.html`** (`/v3/api-docs`).

## Public Endpoints
- `GET /api/v1/health` — Backend health check.
- `POST /api/v1/auth/register` — Member registration (`PENDING_ACTIVATION`).
- `POST /api/v1/auth/login` — Authenticate and receive 8-hour Bearer JWT.
- `POST /api/v1/payments/webhook` — Cashfree webhook (verified via `x-webhook-timestamp` + `x-webhook-signature` HMAC-SHA256).

## Authenticated Common
- `GET /api/v1/auth/me`, `PUT /api/v1/auth/profile`, `POST /api/v1/auth/change-password`
- `GET /api/v1/policies/current`
- `GET /api/v1/books` (`q`, `categoryId`, `authorId`, `newArrivals`, `availableOnly`, `sortBy`, `sortDir`, `page`, `size=10`)
- `GET /api/v1/books/new-arrivals`, `GET /api/v1/books/{id}`, `GET /api/v1/authors`, `GET /api/v1/categories`

## Member (`ROLE_MEMBER`)
- `GET /api/v1/members/dashboard`
- `POST /api/v1/loans/borrow` — Directly borrow one available physical copy (`{ bookId, notes? }`; member identity derived strictly from JWT principal; returns Loan ID, title, accession number, issue date, due date).
- `GET /api/v1/loans/my/eligibility`, `/active`, `/history`, `POST /api/v1/loans/{id}/renew`
- `POST /api/v1/reservations`, `GET /api/v1/reservations/my`, `POST /api/v1/reservations/{id}/cancel`
- `GET /api/v1/fines/my`, `/summary`, `POST /api/v1/payments/orders`, `POST /api/v1/payments/orders/{orderId}/verify`, `GET /api/v1/payments/my`, `GET /api/v1/payments/{orderId}`

## Librarian (`ROLE_LIBRARIAN` / `ROLE_ADMIN`)
- `GET /api/v1/librarian/dashboard`
- `GET/POST/PUT/DELETE /api/v1/librarian/books/**`, `/authors/**`, `/categories/**` (`POST /librarian/books` accepts optional `initialCopies` 0–100 & `accessionPrefix`)
- `PUT /api/v1/librarian/books/{id}/inventory` — Transactional target active copy quantity adjustment (creates new `AVAILABLE` physical copies or safely retires eligible `AVAILABLE` copies; supports explicit `copyIdsToRetire`; never retires `ON_LOAN`/`RESERVED` copies and never deletes history).
- `GET/POST/PUT /api/v1/librarian/copies/**`, `POST /api/v1/librarian/copies/bulk` (add 1–100 unique `AVAILABLE` copies), `POST /api/v1/librarian/copies/{id}/retire` (safely retire eligible copy, preserving accession history)
- `GET /api/v1/librarian/members/**`, `/pending`, `/by-college-id/{collegeId}`, `POST /{id}/activate`, `POST /{id}/reject`
- `GET /api/v1/librarian/circulation/eligibility/{collegeId}`, `/member/{id}/active`, `/overdue`
- `POST /api/v1/librarian/circulation/issue`, `/return`, `/lost-damaged`
- `GET /api/v1/librarian/reservations`, `POST /expire-holds`
- `GET /api/v1/librarian/fines`, `GET /api/v1/librarian/payments`, `POST /api/v1/librarian/payments/desk`
- `GET/POST /api/v1/librarian/overrides`
- `GET /api/v1/librarian/reports/most-borrowed`, `/no-dues/{collegeId}`

## Admin (`ROLE_ADMIN`)
- `GET /api/v1/admin/dashboard`
- `GET /api/v1/admin/accounts/**`, `POST /api/v1/admin/librarians`, `POST /api/v1/admin/accounts/{id}/activate`, `/deactivate`
- `PUT /api/v1/admin/policies`
- `GET /api/v1/admin/overrides`, `POST /api/v1/admin/overrides/{id}/review`
- `GET /api/v1/admin/reports/most-borrowed`

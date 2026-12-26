# Official Problem Statement — CODETHON Digital Library Management System

**Capstone Title:** Capstone 03: Digital Library Management System  
**Capstone ID:** `TTT-JFS-03`  
**Brand / Project Name:** LIBRA

> **Source Transparency Note:** An external original document file (PDF/DOCX) was not present inside `documentation/` at audit time. This file records the complete confirmed requirements, rules, and constraints supplied during the project specification sessions.

---

## 1. Mandatory Technology Stack
- **Frontend:** Vue.js 3, Vite, Composition API, Vue Router 4, Pinia, Vuetify 3, Axios, Vitest, Vue Test Utils (JavaScript chosen consistently for maintainability and alignment with existing Phase 1 scaffold).
- **Backend:** Java 21, Spring Boot 3.x (`3.5.16`), Spring Web, Spring Data JPA, Hibernate, Spring Security, JWT (8-hour validity), Jakarta Bean Validation, springdoc-openapi, Flyway, Maven.
- **Database:** MySQL 8.
- **Testing:** JUnit 5, Mockito, MockMvc, `@DataJpaTest`, Vitest, Vue Test Utils.
- **Deployment:** Docker Compose (MySQL 8, Backend, Frontend).

---

## 2. User Roles
1. **MEMBER** (Student / Faculty): Register (pending activation), login, dashboard, OPAC search & browse, view book/copy availability, reserve unavailable books, cancel own reservations anytime, view active loans & borrowing history, renew eligible loans once, view fines, partial/full Cashfree payments, payment history & receipts, profile & password change.
2. **LIBRARIAN**: Dashboard, manage book titles / physical copies / authors / categories, register & activate members, search members by college ID, issue & return books (barcode-scanner keyboard friendly), manage FIFO reservation queue & 2-day holds, overdue returns, fine management, lost/damaged copy workflow, reports & no-dues clearance, request borrowing-restriction overrides.
3. **ADMIN**: Dashboard, manage librarian & member accounts, create librarian accounts, deactivate accounts, configure loan policies, review & approve/reject librarian override requests, system-level reports & monitoring.

---

## 3. Confirmed Business Rules
| Rule | Confirmed Value / Behavior |
|---|---|
| Student maximum active loans | `3` |
| Faculty maximum active loans | `10` |
| Student loan period | `14` days |
| Faculty loan period | `30` days |
| Default overdue fine | `₹2` per overdue day (`BigDecimal`) |
| Fine issue block threshold | Block when unpaid fines **strictly exceed `₹100`** (`₹100.00` itself does NOT block) |
| Loan renewal | Once (`maxRenewals = 1`), **only if no active reservation exists** for that book title |
| Reservation eligibility | Only when `0` physical copies are currently available |
| Reservation queue | FIFO (First In, First Out) |
| Reservation pickup hold | Exactly `2` days (auto-expired by scheduled backend job) |
| Reservation cancellation | Members may cancel their own reservations at any time (waiting or held) |
| Member registration fields | College ID (unique), full name, email (unique), department, member type (`STUDENT`/`FACULTY`), password + confirm password |
| Member activation | Pending until activated by Librarian |
| Initial Admin account | Environment-variable-driven idempotent bootstrap (no public Admin registration, no hardcoded default password) |
| Librarian account creation | Admin creates librarian accounts |
| Book title deletion | Blocked while any physical copy is currently on loan |
| Lost / Damaged copies | Separate workflow from normal return; charges configurable (no arbitrary hardcoded fee) |
| Restriction override | Librarian requests; **only Admin** can approve or reject |
| Payment gateway | Cashfree (real backend-controlled PG Orders API + HMAC-SHA256 webhook verification); partial & full payments |
| OPAC pagination | Default `10` results per page; server-side search, filter, sort |
| OPAC search performance target | `< 500 ms` for ~50,000 physical copies (indexed SQL queries) |
| New arrivals | Books added within the last 30 days |
| JWT validity | `8` hours |

---

## 4. Open / Unresolved Policies Kept Configurable
- Exact replacement fee amount for `LOST` copies (`loan_policies.lost_replacement_fee`, nullable).
- Exact damage fee amount for `DAMAGED` copies (`loan_policies.damaged_fee`, nullable).
- Exact fine-to-payment allocation strategy if member does not explicitly pick fines (implemented as explicit fine selection or oldest-first FIFO fallback, documented clearly in `SECURITY.md` / `API_DOCUMENTATION.md`).
- Whether an Admin override applies once (consumed upon issue — default implemented for safety) vs. for a time window.
- Renewal extension rule when overdue (documented in `IMPLEMENTATION_REPORT.md`).

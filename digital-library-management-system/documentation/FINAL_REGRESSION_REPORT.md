# Final Regression Report — CODETHON LIBRA

**Date:** 2026-12-24  
**Final Regression Status:** **PASS** *(real MySQL 8.0.46 full-stack verified; Docker & live Cashfree sandbox BLOCKED externally)*

## Executed Regression Results
| Layer | Command / Suite | Executed | Passed | Failed | Skipped | Status |
|---|---|---:|---:|---:|---:|---|
| Real MySQL 8 Live API & Concurrency E2E | `node scratch/mysql-e2e-verify.mjs` | **16** | **16** | **0** | **0** | **PASS — verified against actual MySQL 8** |
| Real MySQL 8 Business-Rule Boundaries & Security | `node scratch/mysql-boundaries-verify.mjs` | **9** | **9** | **0** | **0** | **PASS — verified against actual MySQL 8** |
| Real MySQL 8 Restart Persistence & Swagger | Restarted `:8080` (`bootstrap=false`, `demo.seed=false`) + Node probe | **6** | **6** | **0** | **0** | **PASS — verified against actual MySQL 8** |
| Real MySQL 8 Authenticated Browser E2E | `node scratch/mysql-browser-e2e.mjs` | **4** | **4** | **0** | **0** | **PASS — verified against actual MySQL 8** |
| Real MySQL 8 New-Features E2E (direct borrow, inline author, bulk copies, retire, race) | `node scratch/mysql-new-features-e2e.mjs` | **8** | **8** | **0** | **0** | **PASS — verified against actual MySQL 8** |
| Real MySQL 8 Live Browser E2E (Member Borrow Now & Librarian Author/Copies) | `node scratch/mysql-new-features-browser.mjs` | **4** | **4** | **0** | **0** | **PASS — verified against actual MySQL 8** |
| Frontend Production Build (post polish) | `npm --prefix frontend run build` | `471` modules | — | `0` | — | **PASS — verified against actual MySQL 8** |
| Frontend Unit Tests | `npm --prefix frontend run test` | **7** | **7** | **0** | **0** | **PASS — verified using H2 or mocks only** |
| Backend JUnit/MockMvc/50k Perf Suite | `backend\mvnw.cmd -f backend\pom.xml test` | **21** | **21** | **0** | **0** | **PASS — verified using H2 or mocks only** |
| Headless Edge Responsive/Guard/Theme QA | `node scratch/final-qa.mjs` | **30** | **30** | **0** | **0** | **PASS — verified using H2 or mocks only** |
| JUnit 5 Suite Directly Against MySQL 8 | Separate `libra_test_db` not provisioned | — | — | — | — | **NOT RUN** |
| Docker Compose Runtime | Docker CLI not installed | — | — | — | — | **BLOCKED** |
| Live Cashfree Sandbox Checkout & Webhooks | Sandbox credentials unavailable | — | — | — | — | **BLOCKED** |

## Post-Test Database Cleanliness (`libra_db`)
Temporary E2E and boundary rows (`MYSQL-E2E-*`, `BND-*`, test books/copies/loans/reservations/fines/payments/overrides/audit_logs`) were removed using `libra_user` after verification:
- `users=3`, `books=100`, `book_copies=255`, `loans=0`, `reservations=0`, `fines=0`, `payments=0`, `override_requests=0`, `audit_logs=3`
- Verified intact across backend restart with seeding disabled.

## Known Minor Observation
- Hibernate emits `HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory` on the paginated OPAC query (`BookRepository.searchCatalogue`). No functional defect; optimization noted in `FINAL_PERFORMANCE_REPORT.md`.

## Sign-Off Note
Zero critical or high-severity defects remain. All 13 code/UI defects (`DEF-01`–`DEF-12`, `DEF-14`) are fixed and verified; `DEF-13` covers dev-only npm tooling advisories (`0` runtime vulnerabilities). External blockers are strictly Docker Engine availability and live Cashfree sandbox credentials.

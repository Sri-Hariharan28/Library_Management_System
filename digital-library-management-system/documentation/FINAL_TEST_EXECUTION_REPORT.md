# Final Test Execution Report — CODETHON LIBRA

**Date:** 2026-12-24

| Test Suite | Command / Runner | Result | Status |
|---|---|---|---|
| MySQL 8.0.46 live API, concurrency, FIFO & RBAC E2E | `node scratch/mysql-e2e-verify.mjs` | **16/16 PASS** (health, 3 JWT logins, 3 dashboards, 5×403 RBAC, OPAC 100 titles/New Arrivals, reg→pending→activate, concurrent double-issue `[201,422]`, delete block, 1× renewal, FIFO `1,2`, hold→cancel→promote→release, lost copy no fee, override Admin-only, no-dues, policy, Cashfree fail-closed) | **PASS — verified against actual MySQL 8** |
| MySQL 8.0.46 business-rule boundary & security suite | `node scratch/mysql-boundaries-verify.mjs` | **9/9 PASS** (Student `3/14d`, Faculty `10/30d`, overdue `₹2/day`, exact `₹100` allowed vs `₹102` blocked, partial `₹50`/full `₹52` desk payments & unique receipts, IDOR `403`, renewal blocked by reservation + 2-day hold expiry, policy update+restore, deactivation JWT `401`, SQLi & XSS) | **PASS — verified against actual MySQL 8** |
| MySQL 8.0.46 restart persistence & Swagger check | Inline Node probe against restarted `:8080` (`bootstrap=false`, `demo.seed=false`) | `health=UP`, `swaggerHttp=200`, all 3 demo logins `200` (`exp=28800`), `persistedBooks=100`, `persistedCopies=255`, `persistedUsers=1` member (`3` total users) | **PASS — verified against actual MySQL 8** |
| Live authenticated browser E2E (Headless Edge) | `node scratch/mysql-browser-e2e.mjs` | **4/4 PASS** (Member → `/member/dashboard`, OPAC MySQL books loaded, Librarian → `/librarian/dashboard`, Admin → `/admin/dashboard`; `0` console errors, `0` page errors, `0` failed HTTP) | **PASS — verified against actual MySQL 8** |
| MySQL 8.0.46 new-features E2E (direct borrow, inline author, bulk copies, safe retire, concurrency race) | `node scratch/mysql-new-features-e2e.mjs` | **8/8 PASS** (create author + `409` dup, create book + 3 copies, bulk +2 copies = 5 unique, retire 1 = `5/4/1`, member borrow `201` + `ON_LOAN`, dup `409`/RBAC `403`/unsafe retire & rename `422`/reserve-available `422`, concurrent borrow final copy `[201,422]`, reserve when 0 avail FIFO `#1`) | **PASS — verified against actual MySQL 8** |
| Live authenticated browser E2E — updated Member & Librarian UI | `node scratch/mysql-new-features-browser.mjs` | **`hasBorrowBtn: true`, `hasCreateAuthor: true`, `hasInitCopies: true`, `hasCopiesUi: true`**; `0` console errors, `0` page errors, `0` failed HTTP | **PASS — verified against actual MySQL 8** |
| Backend clean compile & JUnit/MockMvc/Perf suite | `backend\mvnw.cmd -f backend\pom.xml test` | **21/21 PASS, 0 FAIL, 0 SKIP** (`54.47s`) — includes `MemberBorrowAndInventoryTest` (`4/4`) + 50k copy benchmark & Cashfree HMAC tests | **PASS — verified using H2 or mocks only** |
| Frontend Vitest unit tests | `npm --prefix frontend run test` | `1` file, **`7/7` passed** (`11.76s` total, `334ms` tests) | **PASS — verified using H2 or mocks only** |
| Frontend production build | `npm --prefix frontend run build` | `471 modules`, `7.03s`, `0` errors, `0` warnings | **PASS — verified against actual MySQL 8** |
| Frontend production security audit | `npm --prefix frontend audit --omit=dev` | `0 vulnerabilities` | **PASS — verified using H2 or mocks only** |
| Headless Edge responsive QA (6 viewports + guards + theme) | `node scratch/final-qa.mjs` | `24/24` responsive, `6/6` guards, `0` console/page errors, `0` broken imports | **PASS — verified using H2 or mocks only** |
| JUnit 5 suite executed directly against MySQL 8 schema | Not run on separate `libra_test_db` | `libra_user` is scoped strictly to `libra_db.*`; live API + boundary suites (`25` checks) covered the real MySQL 8 runtime behavior instead | **NOT RUN** |
| Docker Compose runtime check | Requires Docker Engine | Docker CLI not installed on host | **BLOCKED** |
| Live Cashfree Sandbox payment & webhook | Requires Cashfree sandbox keys | Credentials not configured | **BLOCKED** |

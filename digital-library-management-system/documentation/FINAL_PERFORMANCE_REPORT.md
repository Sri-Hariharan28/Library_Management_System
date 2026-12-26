# Final Performance Report — CODETHON LIBRA

**Date:** 2026-12-24  
**Official Target:** OPAC catalogue search under **`500 ms`** for **`50,000` physical copies**.

## Measured Results (`CataloguePerformanceBenchmarkTest` — H2 `MODE=MySQL`)
Environment: OpenJDK Temurin `21.0.13.1`, H2 `2.3.232` in `MODE=MySQL` (with exact Flyway `V1` + `V2` schema and indexes). **50,000** rows in `book_copies` via JDBC batch insert:

| Query Scenario | Dataset Size | Measured Latency | Target | Status |
|---|---:|---:|---:|---|
| Title + Available-only search (`"Algorithms"`, page 0, size 10) | 50,000 copies | **9 ms** | < 500 ms | **PASS — verified using H2 or mocks only** |
| Exact ISBN-13 search (`"9780262046305"`, page 0, size 10) | 50,000 copies | **56 ms** | < 500 ms | **PASS — verified using H2 or mocks only** |
| Unfiltered paginated browse (page 5, size 10) | 50,000 copies | **39 ms** | < 500 ms | **PASS — verified using H2 or mocks only** |

## Real MySQL 8.0.46 Runtime Verification
| Scenario | Status | Notes |
|---|---|---|
| Live MySQL 8 indexes verified (`uk_loans_active_copy_lock`, `idx_reservations_fifo`, `idx_reservations_hold_exp`, `idx_loans_due_date`, `idx_loans_member_status`) | **PASS — verified against actual MySQL 8** | Inspected directly on `libra_db` (`16` app tables, `27` foreign keys). |
| OPAC search, filter, 10/page pagination & New Arrivals over TCP (`100` titles / `255` copies) | **PASS — verified against actual MySQL 8** | Fast interactive response during API + headless Edge browser E2E. |
| 50,000-copy benchmark over live MySQL 8 TCP/InnoDB | **NOT RUN** | Not loaded into `libra_db` to preserve the clean 100-title/255-copy demo catalogue. |

## Efficiency & Query Observation
- Batched copy count summary query (`summarizeCountsByBookIds`) avoids N+1 queries on OPAC pages.
- `@EntityGraph` eager loading prevents lazy-loading cascades (`open-in-view=false`).
- Observed Hibernate warning during paginated OPAC search: `HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory`. Functionally accurate on 100 titles; consider splitting into an ID page query + `@EntityGraph` detail fetch before scaling to very large title counts.

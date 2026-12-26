# Database Design — CODETHON LIBRA (MySQL 8)

## Tables (15)
| Table | Purpose | Key Constraints / Indexes |
|---|---|---|
| `users` | Unified accounts (`ADMIN`, `LIBRARIAN`, `MEMBER`) | `UNIQUE(email)`, `UNIQUE(college_id)`, `idx_users_role_status` |
| `loan_policies` | Configurable policy defaults (`DEFAULT` row) | `UNIQUE(policy_key)`, nullable `lost_replacement_fee` & `damaged_fee` |
| `authors` | Normalized book authors | `UNIQUE(name)` |
| `categories` | Normalized book categories | `UNIQUE(name)` |
| `books` | Bibliographic titles | `UNIQUE(isbn13)`, `idx_books_title`, `idx_books_pub_year`, `idx_books_created_at` |
| `book_authors` | Many-to-many join (`books` ↔ `authors`) | Composite PK `(book_id, author_id)` |
| `book_categories` | Many-to-many join (`books` ↔ `categories`) | Composite PK `(book_id, category_id)` |
| `book_copies` | Individual physical copies | `UNIQUE(accession_number)`, `idx_copies_book_status` |
| `override_requests` | Librarian → Admin override workflow | FK `member_id`, `requested_by`, `reviewed_by` |
| `loans` | Active & historical circulation records | **`UNIQUE(active_copy_lock)`** (guarantees max 1 ACTIVE loan per copy at DB level), `idx_loans_due_date` |
| `reservations` | FIFO waitlist & 2-day held copies | `idx_reservations_fifo (book_id, status, requested_at)`, `idx_reservations_hold_exp` |
| `fines` | Overdue, lost, and damaged assessments | `DECIMAL(10,2)`, `idx_fines_member_status` |
| `payments` | Cashfree & desk payment orders | `UNIQUE(order_id)`, `UNIQUE(receipt_number)` |
| `payment_allocations` | FIFO fine-to-payment mapping | FK `payment_id`, `fine_id` |
| `payment_events` | Idempotent gateway webhook audit log | `UNIQUE(event_id)` |
| `audit_logs` | Immutable action trail | `idx_audit_entity`, `idx_audit_created` |

*(Count note: 16 tables total including `audit_logs`.)*

## Performance Note (50k Physical Copies Target)
- OPAC queries run server-side with pagination (`size=10` default) and batched copy count aggregation (`summarizeCountsByBookIds`) to prevent N+1 queries.
- For large production MySQL 8 deployments (>50,000 copies), consider adding a MySQL `FULLTEXT` index on `books(title, publisher)` if prefix/substring `LIKE '%q%'` queries need further acceleration.

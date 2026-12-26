# User Guide — CODETHON LIBRA

## 1. Initial Admin Setup & Librarian Creation
- Start the backend once with `LIBRA_ADMIN_BOOTSTRAP_ENABLED=true`, `LIBRA_ADMIN_EMAIL`, `LIBRA_ADMIN_NAME`, and `LIBRA_ADMIN_PASSWORD`.
- Sign in at `/login`, change the initial password under **Profile**, then create Librarian accounts under **Admin → Librarian Management**.

## 2. Member Workflow
1. Register at `/register` with College ID, Name, Email, Department, Member Type (`Student` or `Faculty`), and password.
2. Wait for a Librarian to activate your account under **Pending Activations**.
3. Sign in to view your **Dashboard**, browse **Explore Books** (OPAC) with combined **Title / ISBN-13 / Author / Domain (Category)** filters and active filter chips, click **Borrow Now** on any available title for instant copy allocation (Student: max `3`, `14d`; Faculty: max `10`, `30d`; unpaid fines strictly `> ₹100` block borrowing), **Reserve** unavailable titles (FIFO queue, **2-day** hold), cancel reservations anytime, renew eligible loans **once** (when unreserved), view fines (`₹2/day`), pay partially/fully via Cashfree, and download/print receipts.

## 3. Librarian Workflow
- **Dashboard:** Monitor available copies, low/out-of-stock titles, overdue returns, pending activations, and FIFO waitlist.
- **Books & Inventory / Physical Copies:** Add titles (with inline **Create New Author** without losing entered fields, plus optional **Initial Physical Copies** & accession prefix), click **Edit Inventory** to change target active quantity (auto-adds new `AVAILABLE` copies or lets you preview and safely retire eligible `AVAILABLE` copies without losing history), view real derived copy counts (`Available / Total`, `On Loan`, `Reserved`, `Lost`, `Damaged`, `Retired`), bulk-add or single-add unique accession-numbered copies, safely edit eligible copies, and retire unused copies while preserving accession history.
- **Issue / Return Desk:** Scan/type College ID + press `Enter`, verify eligibility, scan/type Accession Number, confirm issue or normal return.
- **Lost & Damaged Books:** Process lost/damaged copies separately from normal returns.
- **Pending Activations:** Approve or reject newly registered students and faculty.
- **Reports & Analytics:** Run printable **No-Dues Clearance** checks and view most-borrowed titles by date range.
- **Override Requests:** Submit borrowing-restriction override requests (only Admin can approve/reject).

## 4. Admin Workflow
- Manage members, librarians, and account activation/deactivation.
- Configure `loan_policies` defaults.
- Review, approve, or reject Librarian override requests with remarks.
- Inspect system-wide dashboard metrics and reports.

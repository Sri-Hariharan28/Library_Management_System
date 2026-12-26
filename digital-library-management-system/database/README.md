# Database Migrations Reference

The single source of truth for the MySQL 8 database schema and sample catalogue is located in:

- `backend/src/main/resources/db/migration/V1__init_schema.sql` — Normalized schema (15 tables, constraints, unique active-loan lock, search/FIFO indexes).
- `backend/src/main/resources/db/migration/V2__seed_policies_and_sample_catalogue.sql` — Default `loan_policies` row + **100 sample book titles, 93 authors, 12 categories, and 255 physical copies** (`LIB-01001`–`LIB-01255`). Contains **no** passwords, **no** default admin accounts, and **no** fake payment records.

Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`; Flyway owns every schema change.

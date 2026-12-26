-- ============================================================================
-- CODETHON LIBRA — V1 Initial Schema (MySQL 8 / ANSI-compatible for H2 tests)
-- Single source of truth via Flyway (Hibernate ddl-auto=validate)
-- ============================================================================

CREATE TABLE users (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    college_id           VARCHAR(40)  NULL,
    full_name            VARCHAR(120) NOT NULL,
    email                VARCHAR(160) NOT NULL,
    password_hash        VARCHAR(255) NOT NULL,
    department           VARCHAR(100) NULL,
    role                 VARCHAR(20)  NOT NULL,
    member_type          VARCHAR(20)  NULL,
    account_status       VARCHAR(30)  NOT NULL,
    rejection_reason     VARCHAR(255) NULL,
    must_change_password BOOLEAN      NOT NULL DEFAULT FALSE,
    activated_by         BIGINT       NULL,
    activated_at         DATETIME     NULL,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_college_id UNIQUE (college_id),
    CONSTRAINT fk_users_activated_by FOREIGN KEY (activated_by) REFERENCES users(id)
);

CREATE INDEX idx_users_role_status ON users(role, account_status);
CREATE INDEX idx_users_department ON users(department);
CREATE INDEX idx_users_full_name ON users(full_name);

CREATE TABLE loan_policies (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    policy_key            VARCHAR(40)   NOT NULL,
    student_max_books     INT           NOT NULL DEFAULT 3,
    student_loan_days     INT           NOT NULL DEFAULT 14,
    faculty_max_books     INT           NOT NULL DEFAULT 10,
    faculty_loan_days     INT           NOT NULL DEFAULT 30,
    fine_per_day          DECIMAL(10,2) NOT NULL DEFAULT 2.00,
    fine_block_threshold  DECIMAL(10,2) NOT NULL DEFAULT 100.00,
    max_renewals          INT           NOT NULL DEFAULT 1,
    reservation_hold_days INT           NOT NULL DEFAULT 2,
    lost_replacement_fee  DECIMAL(10,2) NULL,
    damaged_fee           DECIMAL(10,2) NULL,
    updated_by            BIGINT        NULL,
    updated_at            DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_loan_policies_key UNIQUE (policy_key),
    CONSTRAINT fk_loan_policies_updated_by FOREIGN KEY (updated_by) REFERENCES users(id)
);

CREATE TABLE authors (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(160) NOT NULL,
    biography  VARCHAR(1000) NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_authors_name UNIQUE (name)
);

CREATE INDEX idx_authors_name ON authors(name);

CREATE TABLE categories (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_categories_name UNIQUE (name)
);

CREATE INDEX idx_categories_name ON categories(name);

CREATE TABLE books (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    isbn13           VARCHAR(20)  NULL,
    title            VARCHAR(255) NOT NULL,
    edition          VARCHAR(60)  NULL,
    publisher        VARCHAR(160) NULL,
    publication_year INT          NULL,
    language         VARCHAR(60)  NOT NULL DEFAULT 'English',
    shelf_location   VARCHAR(80)  NULL,
    description      TEXT         NULL,
    cover_image_url  VARCHAR(500) NULL,
    created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_books_isbn13 UNIQUE (isbn13)
);

CREATE INDEX idx_books_title ON books(title);
CREATE INDEX idx_books_pub_year ON books(publication_year);
CREATE INDEX idx_books_created_at ON books(created_at);

CREATE TABLE book_authors (
    book_id   BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    PRIMARY KEY (book_id, author_id),
    CONSTRAINT fk_book_authors_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT fk_book_authors_author FOREIGN KEY (author_id) REFERENCES authors(id)
);

CREATE INDEX idx_book_authors_author ON book_authors(author_id);

CREATE TABLE book_categories (
    book_id     BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    PRIMARY KEY (book_id, category_id),
    CONSTRAINT fk_book_categories_book FOREIGN KEY (book_id) REFERENCES books(id) ON DELETE CASCADE,
    CONSTRAINT fk_book_categories_category FOREIGN KEY (category_id) REFERENCES categories(id)
);

CREATE INDEX idx_book_categories_category ON book_categories(category_id);

CREATE TABLE book_copies (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    book_id            BIGINT       NOT NULL,
    accession_number   VARCHAR(60)  NOT NULL,
    acquisition_date   DATE         NULL,
    condition_status   VARCHAR(20)  NOT NULL DEFAULT 'GOOD',
    circulation_status VARCHAR(20)  NOT NULL DEFAULT 'AVAILABLE',
    shelf_location     VARCHAR(80)  NULL,
    notes              VARCHAR(500) NULL,
    created_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_book_copies_accession UNIQUE (accession_number),
    CONSTRAINT fk_book_copies_book FOREIGN KEY (book_id) REFERENCES books(id)
);

CREATE INDEX idx_copies_book_status ON book_copies(book_id, circulation_status);
CREATE INDEX idx_copies_circ_status ON book_copies(circulation_status);

CREATE TABLE override_requests (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id            BIGINT       NOT NULL,
    requested_by         BIGINT       NOT NULL,
    reviewed_by          BIGINT       NULL,
    restriction_type     VARCHAR(40)  NOT NULL,
    restriction_snapshot VARCHAR(500) NULL,
    reason               VARCHAR(500) NOT NULL,
    status               VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    admin_remarks        VARCHAR(500) NULL,
    requested_at         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at          DATETIME     NULL,
    consumed_at          DATETIME     NULL,
    CONSTRAINT fk_override_member FOREIGN KEY (member_id) REFERENCES users(id),
    CONSTRAINT fk_override_requested_by FOREIGN KEY (requested_by) REFERENCES users(id),
    CONSTRAINT fk_override_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users(id)
);

CREATE INDEX idx_override_status ON override_requests(status, requested_at);
CREATE INDEX idx_override_member ON override_requests(member_id, status);

CREATE TABLE loans (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id           BIGINT       NOT NULL,
    copy_id             BIGINT       NOT NULL,
    issued_by           BIGINT       NOT NULL,
    returned_to         BIGINT       NULL,
    issue_date          DATE         NOT NULL,
    due_date            DATE         NOT NULL,
    return_date         DATE         NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    renewal_count       INT          NOT NULL DEFAULT 0,
    -- Holds copy_id while loan is ACTIVE; set to NULL when closed.
    -- Guarantees at most one ACTIVE loan per physical copy at DB level.
    active_copy_lock    BIGINT       NULL,
    override_request_id BIGINT       NULL,
    notes               VARCHAR(500) NULL,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_loans_active_copy_lock UNIQUE (active_copy_lock),
    CONSTRAINT fk_loans_member FOREIGN KEY (member_id) REFERENCES users(id),
    CONSTRAINT fk_loans_copy FOREIGN KEY (copy_id) REFERENCES book_copies(id),
    CONSTRAINT fk_loans_issued_by FOREIGN KEY (issued_by) REFERENCES users(id),
    CONSTRAINT fk_loans_returned_to FOREIGN KEY (returned_to) REFERENCES users(id),
    CONSTRAINT fk_loans_override FOREIGN KEY (override_request_id) REFERENCES override_requests(id)
);

CREATE INDEX idx_loans_member_status ON loans(member_id, status);
CREATE INDEX idx_loans_due_date ON loans(status, due_date);
CREATE INDEX idx_loans_copy_status ON loans(copy_id, status);
CREATE INDEX idx_loans_issue_date ON loans(issue_date);

CREATE TABLE reservations (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    book_id             BIGINT       NOT NULL,
    member_id           BIGINT       NOT NULL,
    copy_id             BIGINT       NULL,
    status              VARCHAR(20)  NOT NULL DEFAULT 'WAITING',
    requested_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    held_at             DATETIME     NULL,
    hold_expires_at     DATETIME     NULL,
    resolved_at         DATETIME     NULL,
    cancellation_reason VARCHAR(255) NULL,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reservations_book FOREIGN KEY (book_id) REFERENCES books(id),
    CONSTRAINT fk_reservations_member FOREIGN KEY (member_id) REFERENCES users(id),
    CONSTRAINT fk_reservations_copy FOREIGN KEY (copy_id) REFERENCES book_copies(id)
);

CREATE INDEX idx_reservations_fifo ON reservations(book_id, status, requested_at);
CREATE INDEX idx_reservations_member ON reservations(member_id, status);
CREATE INDEX idx_reservations_hold_exp ON reservations(status, hold_expires_at);

CREATE TABLE fines (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id   BIGINT        NOT NULL,
    loan_id     BIGINT        NULL,
    copy_id     BIGINT        NULL,
    fine_type   VARCHAR(20)   NOT NULL,
    amount      DECIMAL(10,2) NOT NULL,
    paid_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    status      VARCHAR(20)   NOT NULL DEFAULT 'UNPAID',
    reason      VARCHAR(255)  NULL,
    assessed_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fines_member FOREIGN KEY (member_id) REFERENCES users(id),
    CONSTRAINT fk_fines_loan FOREIGN KEY (loan_id) REFERENCES loans(id),
    CONSTRAINT fk_fines_copy FOREIGN KEY (copy_id) REFERENCES book_copies(id)
);

CREATE INDEX idx_fines_member_status ON fines(member_id, status);
CREATE INDEX idx_fines_loan_type ON fines(loan_id, fine_type);

CREATE TABLE payments (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id          BIGINT        NOT NULL,
    order_id           VARCHAR(80)   NOT NULL,
    gateway_order_id   VARCHAR(100)  NULL,
    gateway_payment_id VARCHAR(100)  NULL,
    payment_session_id VARCHAR(255)  NULL,
    receipt_number     VARCHAR(60)   NULL,
    amount             DECIMAL(10,2) NOT NULL,
    currency           VARCHAR(10)   NOT NULL DEFAULT 'INR',
    payment_method     VARCHAR(40)   NOT NULL,
    status             VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    failure_reason     VARCHAR(255)  NULL,
    recorded_by        BIGINT        NULL,
    created_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_at        DATETIME      NULL,
    updated_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_payments_order_id UNIQUE (order_id),
    CONSTRAINT uk_payments_receipt UNIQUE (receipt_number),
    CONSTRAINT fk_payments_member FOREIGN KEY (member_id) REFERENCES users(id),
    CONSTRAINT fk_payments_recorded_by FOREIGN KEY (recorded_by) REFERENCES users(id)
);

CREATE INDEX idx_payments_member_status ON payments(member_id, status);

CREATE TABLE payment_allocations (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_id       BIGINT        NOT NULL,
    fine_id          BIGINT        NOT NULL,
    allocated_amount DECIMAL(10,2) NOT NULL,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_alloc_payment FOREIGN KEY (payment_id) REFERENCES payments(id),
    CONSTRAINT fk_alloc_fine FOREIGN KEY (fine_id) REFERENCES fines(id)
);

CREATE INDEX idx_alloc_payment ON payment_allocations(payment_id);
CREATE INDEX idx_alloc_fine ON payment_allocations(fine_id);

CREATE TABLE payment_events (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    payment_id         BIGINT       NULL,
    order_id           VARCHAR(80)  NOT NULL,
    event_id           VARCHAR(120) NOT NULL,
    event_type         VARCHAR(60)  NOT NULL,
    payload            TEXT         NULL,
    signature_verified BOOLEAN      NOT NULL DEFAULT FALSE,
    received_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_payment_events_event_id UNIQUE (event_id),
    CONSTRAINT fk_events_payment FOREIGN KEY (payment_id) REFERENCES payments(id)
);

CREATE INDEX idx_payment_events_order ON payment_events(order_id);

CREATE TABLE audit_logs (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id    BIGINT        NULL,
    action      VARCHAR(80)   NOT NULL,
    entity_type VARCHAR(60)   NOT NULL,
    entity_id   VARCHAR(60)   NULL,
    details     VARCHAR(1000) NULL,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_actor FOREIGN KEY (actor_id) REFERENCES users(id)
);

CREATE INDEX idx_audit_entity ON audit_logs(entity_type, entity_id);
CREATE INDEX idx_audit_created ON audit_logs(created_at);

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE IF NOT EXISTS visit_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    visitor_id BIGINT NOT NULL,
    visitor_name VARCHAR(100) NOT NULL,
    host_id BIGINT NOT NULL,
    host_name VARCHAR(100) NOT NULL,
    purpose VARCHAR(255) NOT NULL,
    visit_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    rejection_reason VARCHAR(255),
    check_in DATETIME NULL,
    check_out DATETIME NULL,
    duration_minutes BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_visit_requests PRIMARY KEY (id),
    CONSTRAINT fk_visit_request_visitor FOREIGN KEY (visitor_id)
        REFERENCES users (id) ON DELETE RESTRICT
);

CREATE INDEX idx_visit_requests_visitor_created
    ON visit_requests (visitor_id, created_at);
CREATE INDEX idx_visit_requests_host_status
    ON visit_requests (host_id, status, created_at);
CREATE INDEX idx_visit_requests_status_created
    ON visit_requests (status, created_at);

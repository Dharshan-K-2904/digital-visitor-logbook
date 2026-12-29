ALTER TABLE users
    ADD CONSTRAINT chk_users_role
    CHECK (role IN ('VISITOR', 'HOST', 'SECURITY', 'ADMIN'));

ALTER TABLE visit_requests
    ADD CONSTRAINT chk_visit_request_status
    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CHECKED_IN', 'CHECKED_OUT'));

ALTER TABLE visit_requests
    ADD CONSTRAINT fk_visit_request_host
    FOREIGN KEY (host_id) REFERENCES users (id) ON DELETE RESTRICT;

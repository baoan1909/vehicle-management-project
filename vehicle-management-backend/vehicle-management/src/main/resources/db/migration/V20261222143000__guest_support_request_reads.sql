-- Reading a guest request is personal to each support account and independent of its processing status.
CREATE TABLE operations.guest_support_request_reads (
    account_id uuid NOT NULL REFERENCES iam.accounts(account_id) ON DELETE CASCADE,
    guest_support_request_id uuid NOT NULL REFERENCES operations.guest_support_requests(guest_support_request_id) ON DELETE CASCADE,
    read_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (account_id, guest_support_request_id)
);

CREATE INDEX idx_guest_support_request_reads_request
    ON operations.guest_support_request_reads (guest_support_request_id);

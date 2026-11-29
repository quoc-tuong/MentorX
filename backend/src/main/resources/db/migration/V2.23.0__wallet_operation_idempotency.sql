-- Financial operation idempotency. Each double-entry operation may have one
-- debit and one credit, but retries must not create another entry in the same
-- direction for the same business reference.
CREATE UNIQUE INDEX IF NOT EXISTS ux_wallet_contract_operation
    ON wallet_transactions (reference_id, reference_type, txn_type, direction)
    WHERE reference_type IN ('ACCEPT_CONTRACT', 'RELEASE_CONTRACT', 'REFUND_CONTRACT');

CREATE UNIQUE INDEX IF NOT EXISTS ux_wallet_course_purchase_student
    ON wallet_transactions (wallet_id, reference_id, reference_type, txn_type, direction)
    WHERE reference_type = 'course' AND txn_type = 'COURSE_PURCHASE' AND direction = 'DEBIT';

CREATE UNIQUE INDEX IF NOT EXISTS ux_wallet_appointment_operation
    ON wallet_transactions (reference_id, reference_type, txn_type, direction)
    WHERE reference_type IN ('BOOK_APPOINTMENT', 'RELEASE_APPOINTMENT', 'REFUND_APPOINTMENT');

ALTER TABLE withdrawal_requests ADD COLUMN IF NOT EXISTS completed_by UUID;
ALTER TABLE withdrawal_requests
    ADD CONSTRAINT fk_withdrawal_completed_by
    FOREIGN KEY (completed_by) REFERENCES users(id);

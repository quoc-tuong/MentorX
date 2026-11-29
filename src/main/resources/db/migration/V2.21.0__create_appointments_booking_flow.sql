CREATE TABLE IF NOT EXISTS appointments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    mentor_id UUID NOT NULL,
    user_id UUID NOT NULL,
    mentor_package_id UUID,
    package_title VARCHAR(200),
    package_type VARCHAR(50),
    duration_hours INTEGER,
    price_mxc DECIMAL(10,2),
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL,
    meeting_url VARCHAR(255),
    notes TEXT,
    payment_transaction_group_id UUID,
    release_transaction_group_id UUID,
    refund_transaction_group_id UUID,
    paid_at TIMESTAMP,
    completed_at TIMESTAMP,
    cancelled_at TIMESTAMP,
    cancellation_reason TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE appointments ADD COLUMN IF NOT EXISTS mentor_package_id UUID;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS package_title VARCHAR(200);
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS package_type VARCHAR(50);
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS duration_hours INTEGER;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS price_mxc DECIMAL(10,2);
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS payment_transaction_group_id UUID;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS release_transaction_group_id UUID;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS refund_transaction_group_id UUID;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS paid_at TIMESTAMP;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS completed_at TIMESTAMP;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP;
ALTER TABLE appointments ADD COLUMN IF NOT EXISTS cancellation_reason TEXT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_appointments_mentor') THEN
        ALTER TABLE appointments
            ADD CONSTRAINT fk_appointments_mentor
                FOREIGN KEY (mentor_id) REFERENCES users(id) ON DELETE CASCADE;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_appointments_user') THEN
        ALTER TABLE appointments
            ADD CONSTRAINT fk_appointments_user
                FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_appointments_package') THEN
        ALTER TABLE appointments
            ADD CONSTRAINT fk_appointments_package
                FOREIGN KEY (mentor_package_id) REFERENCES mentor_packages(id) ON DELETE SET NULL;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_appointments_mentor_start ON appointments(mentor_id, start_time);
CREATE INDEX IF NOT EXISTS idx_appointments_user_start ON appointments(user_id, start_time);
CREATE INDEX IF NOT EXISTS idx_appointments_status ON appointments(status);
CREATE INDEX IF NOT EXISTS idx_appointments_payment_group ON appointments(payment_transaction_group_id);

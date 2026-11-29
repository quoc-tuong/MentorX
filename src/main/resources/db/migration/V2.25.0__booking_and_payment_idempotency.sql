ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS idempotency_key_hash VARCHAR(64);

ALTER TABLE appointments
    ADD COLUMN IF NOT EXISTS idempotency_request_hash VARCHAR(64);

CREATE UNIQUE INDEX IF NOT EXISTS ux_appointments_user_idempotency
    ON appointments (user_id, idempotency_key_hash)
    WHERE idempotency_key_hash IS NOT NULL;

ALTER TABLE deposit_orders
    ADD COLUMN IF NOT EXISTS idempotency_key_hash VARCHAR(64);

ALTER TABLE deposit_orders
    ADD COLUMN IF NOT EXISTS idempotency_request_hash VARCHAR(64);

ALTER TABLE deposit_orders
    ADD COLUMN IF NOT EXISTS payment_init_response JSONB;

CREATE UNIQUE INDEX IF NOT EXISTS ux_deposit_user_gateway_idempotency
    ON deposit_orders (user_id, gateway, idempotency_key_hash)
    WHERE idempotency_key_hash IS NOT NULL;

ALTER TABLE refresh_tokens
    ADD COLUMN IF NOT EXISTS family_id UUID;

ALTER TABLE refresh_tokens
    ADD COLUMN IF NOT EXISTS replaced_by_token_hash VARCHAR(64);

ALTER TABLE refresh_tokens
    ADD COLUMN IF NOT EXISTS reuse_detected_at TIMESTAMP;

UPDATE refresh_tokens
SET family_id = id
WHERE family_id IS NULL;

ALTER TABLE refresh_tokens
    ALTER COLUMN family_id SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_family_active
    ON refresh_tokens (family_id, revoked_at);

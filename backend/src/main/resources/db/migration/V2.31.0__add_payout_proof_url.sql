-- Add payout proof URL column to withdrawal_requests
ALTER TABLE withdrawal_requests ADD COLUMN IF NOT EXISTS payout_proof_url VARCHAR(1024);

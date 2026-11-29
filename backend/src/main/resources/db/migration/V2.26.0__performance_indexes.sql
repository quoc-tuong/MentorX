-- V2.26.0__performance_indexes.sql
-- Add performance indexes for high-traffic queries identified in Phase 4 caching and tuning

-- 1. Mentor Profiles Search & Filters
CREATE INDEX IF NOT EXISTS idx_mentor_profiles_rating ON mentor_profiles(average_rating DESC);
CREATE INDEX IF NOT EXISTS idx_mentor_profiles_hourly_rate ON mentor_profiles(hourly_rate_mxc);
CREATE INDEX IF NOT EXISTS idx_users_mentor_status ON users(mentor_status) WHERE mentor_status = 'APPROVED';

-- 2. Notifications (High write/read volume)
CREATE INDEX IF NOT EXISTS idx_notifications_user_read ON notifications(user_id, is_read);
CREATE INDEX IF NOT EXISTS idx_notifications_created_at ON notifications(created_at DESC);

-- 3. Jobs & Proposals (Frequent dashboard queries)
CREATE INDEX IF NOT EXISTS idx_jobs_client_status ON jobs(client_id, status);
CREATE INDEX IF NOT EXISTS idx_proposals_mentor_status ON proposals(mentor_id, status);
CREATE INDEX IF NOT EXISTS idx_proposals_job_id ON proposals(job_id);

-- 4. Contracts (Frequent status checks)
CREATE INDEX IF NOT EXISTS idx_contracts_client_status ON contracts(client_id, status);
CREATE INDEX IF NOT EXISTS idx_contracts_mentor_status ON contracts(mentor_id, status);

-- 5. Wallet & Transactions (Frequent balance queries)
CREATE INDEX IF NOT EXISTS idx_transactions_wallet_created ON transactions(wallet_id, created_at DESC);

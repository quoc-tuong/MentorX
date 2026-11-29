ALTER TABLE proposals
    ADD COLUMN IF NOT EXISTS submission_count INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS withdrawn_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS withdrawal_reason VARCHAR(500);

UPDATE proposals
SET submission_count = 1
WHERE submission_count = 0
  AND (
      submitted_at IS NOT NULL
      OR status IN ('SUBMITTED', 'UNDER_REVIEW', 'SHORTLISTED', 'NEGOTIATING', 'OFFER_ACCEPTED', 'ACCEPTED')
  );

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_proposals_submission_count_nonnegative'
    ) THEN
        ALTER TABLE proposals
            ADD CONSTRAINT chk_proposals_submission_count_nonnegative
            CHECK (submission_count >= 0);
    END IF;
END $$;

COMMENT ON COLUMN proposals.submission_count IS 'Number of successful submissions for this mentor-job proposal.';
COMMENT ON COLUMN proposals.withdrawn_at IS 'Timestamp when the mentor withdrew the proposal.';
COMMENT ON COLUMN proposals.withdrawal_reason IS 'Mentor-provided reason for proposal withdrawal.';

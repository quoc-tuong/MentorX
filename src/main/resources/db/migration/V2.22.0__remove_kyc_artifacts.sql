UPDATE users
SET mentor_status = CASE mentor_status::text
    WHEN 'PENDING_KYC' THEN 'PENDING'::mentor_status
    WHEN 'KYC_SUBMITTED' THEN 'PENDING'::mentor_status
    WHEN 'KYC_VERIFIED' THEN 'APPROVED'::mentor_status
    WHEN 'KYC_REJECTED' THEN 'REJECTED'::mentor_status
    ELSE mentor_status
END
WHERE mentor_status::text IN ('PENDING_KYC', 'KYC_SUBMITTED', 'KYC_VERIFIED', 'KYC_REJECTED');

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM pg_type t
        JOIN pg_enum e ON e.enumtypid = t.oid
        WHERE t.typname = 'mentor_status'
          AND e.enumlabel IN ('PENDING_KYC', 'KYC_SUBMITTED', 'KYC_VERIFIED', 'KYC_REJECTED')
    ) THEN
        ALTER TYPE mentor_status RENAME TO mentor_status_old;
        CREATE TYPE mentor_status AS ENUM (
            'NONE',
            'ACTIVE',
            'PENDING',
            'APPROVED',
            'REJECTED',
            'SUSPENDED',
            'REVOKED'
        );
        ALTER TABLE users
            ALTER COLUMN mentor_status DROP DEFAULT,
            ALTER COLUMN mentor_status TYPE mentor_status
            USING mentor_status::text::mentor_status,
            ALTER COLUMN mentor_status SET DEFAULT 'NONE';
        DROP TYPE mentor_status_old;
    END IF;
END $$;

ALTER TABLE mentor_profiles
    DROP COLUMN IF EXISTS identity_status,
    DROP COLUMN IF EXISTS identity_required,
    DROP COLUMN IF EXISTS identity_document_type,
    DROP COLUMN IF EXISTS document_number_masked,
    DROP COLUMN IF EXISTS identity_document_url,
    DROP COLUMN IF EXISTS identity_document_back_url,
    DROP COLUMN IF EXISTS identity_verified_at,
    DROP COLUMN IF EXISTS identity_verified_by,
    DROP COLUMN IF EXISTS identity_rejection_reason,
    DROP COLUMN IF EXISTS verification_provider,
    DROP COLUMN IF EXISTS verification_metadata;

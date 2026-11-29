DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM users
        GROUP BY lower(trim(email))
        HAVING count(*) > 1
    ) THEN
        RAISE EXCEPTION 'Duplicate user emails differ only by case or whitespace. Merge or rename duplicates before applying V2.37.0__normalize_user_email_case.sql';
    END IF;
END $$;

UPDATE users
SET email = lower(trim(email))
WHERE email <> lower(trim(email));

CREATE UNIQUE INDEX IF NOT EXISTS ux_users_email_lower_active
    ON users (lower(email))
    WHERE deleted_at IS NULL;

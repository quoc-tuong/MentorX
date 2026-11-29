ALTER TABLE wallets DROP CONSTRAINT IF EXISTS wallets_account_type_check;

ALTER TABLE wallets
    ADD CONSTRAINT wallets_account_type_check
    CHECK (account_type::text IN (
        'USER_AVAILABLE',
        'USER_PENDING',
        'JOB_HOLD',
        'ESCROW',
        'PLATFORM_REVENUE',
        'PLATFORM_FLOAT'
    ));

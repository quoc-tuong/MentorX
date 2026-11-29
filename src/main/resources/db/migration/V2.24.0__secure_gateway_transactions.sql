CREATE UNIQUE INDEX IF NOT EXISTS ux_deposit_gateway_txn
    ON deposit_orders (gateway, gateway_txn_id)
    WHERE gateway_txn_id IS NOT NULL;

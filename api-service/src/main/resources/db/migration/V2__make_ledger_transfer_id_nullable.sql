-- Deposits and other external credits have no corresponding internal transfer row.
-- Drop the FK and make transfer_id nullable so ledger entries can exist without a transfer.
ALTER TABLE ledger_entries
    DROP CONSTRAINT IF EXISTS ledger_entries_transfer_id_fkey,
    ALTER COLUMN transfer_id DROP NOT NULL;

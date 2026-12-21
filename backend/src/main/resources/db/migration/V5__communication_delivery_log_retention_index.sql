-- ============================================================================
-- V5: Lets the nightly retention sweep find old delivery logs without scanning the table.
-- ============================================================================

CREATE INDEX IF NOT EXISTS idx_comm_logs_retention
    ON comm_delivery_logs (created_at)
    WHERE status <> 'QUEUED';

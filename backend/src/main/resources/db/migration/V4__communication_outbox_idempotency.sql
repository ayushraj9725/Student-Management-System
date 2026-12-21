-- ============================================================================
-- V4: Communication outbox idempotency (safe crash/retry resume).
-- Re-running a fan-out after a crash must never create duplicate inbox rows or
-- duplicate delivery-log rows, for announcements and for system events alike.
-- ============================================================================

DROP INDEX IF EXISTS uk_comm_inbox_announcement_dedup;

CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_inbox_source_dedup
    ON comm_user_notifications (organization_id, source_type, source_id, recipient_user_id)
    WHERE source_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uk_comm_logs_source_dedup
    ON comm_delivery_logs (organization_id, source_type, source_id, channel, recipient_user_id)
    WHERE source_id IS NOT NULL AND recipient_user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_comm_outbox_finished_cleanup
    ON comm_outbox_jobs (updated_at)
    WHERE status = 'COMPLETED';

CREATE INDEX IF NOT EXISTS idx_comm_inbox_read_cleanup
    ON comm_user_notifications (created_at)
    WHERE is_read = TRUE;

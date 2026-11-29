ALTER TABLE cron_jobs ADD COLUMN consecutive_failures INTEGER NOT NULL DEFAULT 0;
ALTER TABLE cron_jobs ADD COLUMN next_retry_at INTEGER;

UPDATE _schema_version SET version = 40;

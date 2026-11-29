ALTER TABLE dispatch_plans ADD COLUMN IF NOT EXISTS acceptance_status TEXT NOT NULL DEFAULT 'pending';
ALTER TABLE dispatch_plans ADD COLUMN IF NOT EXISTS verified_at BIGINT;

ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS role_card_json TEXT NOT NULL DEFAULT '{}';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS acceptance_criteria TEXT NOT NULL DEFAULT '';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS evidence_required_json TEXT NOT NULL DEFAULT '[]';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS evidence_refs_json TEXT NOT NULL DEFAULT '[]';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS acceptance_status TEXT NOT NULL DEFAULT 'pending';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS acceptance_note TEXT NOT NULL DEFAULT '';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS verified_at BIGINT;
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS verified_by TEXT;
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS worker_outcome TEXT NOT NULL DEFAULT 'done';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS handoff_role TEXT NOT NULL DEFAULT '';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS handoff_reason TEXT NOT NULL DEFAULT '';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS handoff_capsule_json TEXT NOT NULL DEFAULT '{}';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS handoff_status TEXT NOT NULL DEFAULT 'none';
ALTER TABLE dispatch_plan_items ADD COLUMN IF NOT EXISTS handoff_plan_id TEXT;

CREATE INDEX IF NOT EXISTS idx_dispatch_plan_items_acceptance
  ON dispatch_plan_items(plan_id, acceptance_status, updated_at);
CREATE INDEX IF NOT EXISTS idx_dispatch_plans_acceptance
  ON dispatch_plans(conversation_id, acceptance_status, finished_at DESC);

UPDATE _schema_version SET version = 41;

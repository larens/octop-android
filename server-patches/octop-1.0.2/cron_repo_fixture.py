from dataclasses import dataclass
from typing import Any


def default_cron_name(prompt: str, cron_id: str) -> str:
    return prompt.splitlines()[0] if prompt.splitlines() else cron_id


def normalize_cron_task_type(value: str) -> str:
    return value


def _decode_mcp_servers(value: Any) -> list[str]:
    return []


def now_ts() -> int:
    return 100


@dataclass(frozen=True)
class CronJobRow:
    id: int
    cron_id: str
    name: str
    agent_id: str
    user_id: int
    trigger: str
    prompt: str
    session_key: str
    model: str | None
    fresh_thread: int
    enabled: int
    task_type: str
    mcp_servers: list[str]
    last_run_at: int | None
    last_status: str | None
    last_error: str | None
    consecutive_failures: int
    next_retry_at: int | None
    created_at: int
    updated_at: int

    @classmethod
    def from_row(cls, row: dict[str, Any]) -> "CronJobRow":
        values = {
            "trigger": row["schedule_spec"],
            **{key: row[key] for key in cls.__dataclass_fields__ if key != "trigger"},
        }
        return cls(**values)

    def to_public_dict(self, *, include_agent: bool = False) -> dict[str, Any]:
        return {
            "id": self.cron_id,
            "name": self.name,
            "trigger": self.trigger,
            "prompt": self.prompt,
            "session_key": self.session_key,
            "model": self.model,
            "fresh_thread": bool(self.fresh_thread),
            "enabled": bool(self.enabled),
            "task_type": self.task_type,
            "mcp_servers": list(self.mcp_servers),
            "last_run_at": self.last_run_at,
            "last_status": self.last_status,
            "consecutive_failures": self.consecutive_failures,
            **({"agent_id": self.agent_id, "last_error": self.last_error} if include_agent else {}),
        }


class CronJobRepo:
    def __init__(self, db: Any) -> None:
        self._db = db

    def get(self, cron_id: str) -> CronJobRow | None:
        with self._db.connect() as conn:
            row = conn.execute(
                "SELECT * FROM cron_jobs WHERE cron_id = ?", (cron_id,)
            ).fetchone()
        return CronJobRow.from_row(dict(row)) if row is not None else None

    def mark_missed(self, cron_id: str) -> None:
        with self._db.transaction() as conn:
            conn.execute(
                "UPDATE cron_jobs SET enabled = 0, last_status = 'missed' WHERE cron_id = ?",
                (cron_id,),
            )

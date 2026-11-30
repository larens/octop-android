from __future__ import annotations

import importlib.util
import json
import os
import sqlite3
import sys
import tempfile
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path


def _load_module():
    path = Path(__file__).with_name("octop_health_mcp.py")
    spec = importlib.util.spec_from_file_location("octop_health_mcp", path)
    assert spec is not None and spec.loader is not None
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


health_mcp = _load_module()
CST = timezone(timedelta(hours=8))


class HealthMcpTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tempdir = tempfile.TemporaryDirectory()
        self.db_path = Path(self.tempdir.name) / "octop.db"
        with sqlite3.connect(self.db_path) as conn:
            conn.execute(
                "CREATE TABLE mobile_events ("
                "agent_id TEXT NOT NULL, user_id INTEGER NOT NULL, "
                "device_id TEXT NOT NULL, event_id TEXT NOT NULL, "
                "source_type TEXT NOT NULL, source_record_id TEXT, "
                "event_type TEXT NOT NULL, occurred_at INTEGER NOT NULL, "
                "observed_at INTEGER NOT NULL, payload_json TEXT NOT NULL, "
                "privacy_class TEXT NOT NULL, received_at INTEGER NOT NULL, "
                "PRIMARY KEY (agent_id, event_id))"
            )
        self.originals = {
            "OCTOP_DB_PATH": os.environ.get("OCTOP_DB_PATH"),
            "OCTOP_HEALTH_AGENT_ID": os.environ.get("OCTOP_HEALTH_AGENT_ID"),
            "OCTOP_HEALTH_USER_ID": os.environ.get("OCTOP_HEALTH_USER_ID"),
        }
        os.environ["OCTOP_DB_PATH"] = str(self.db_path)
        os.environ["OCTOP_HEALTH_AGENT_ID"] = "18CCXQ"
        os.environ["OCTOP_HEALTH_USER_ID"] = "2"

    def tearDown(self) -> None:
        for key, value in self.originals.items():
            if value is None:
                os.environ.pop(key, None)
            else:
                os.environ[key] = value
        self.tempdir.cleanup()

    def _insert(
        self,
        event_id: str,
        event_type: str,
        day: datetime,
        payload: dict[str, object],
        *,
        agent_id: str = "18CCXQ",
        user_id: int = 2,
        observed_at: datetime | None = None,
        received_at: datetime | None = None,
    ) -> None:
        observed = int((observed_at or day).timestamp() * 1000)
        received = int((received_at or datetime.now(CST)).timestamp())
        with sqlite3.connect(self.db_path) as conn:
            conn.execute(
                "INSERT INTO mobile_events VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    agent_id,
                    user_id,
                    "xiaomi-health-cloud",
                    event_id,
                    "xiaomi_health",
                    event_id,
                    event_type,
                    int(day.timestamp() * 1000),
                    observed,
                    json.dumps(
                        {
                            "data_source": "xiaomi_health_cloud",
                            "timezone_offset_minutes": 480,
                            **payload,
                        }
                    ),
                    "sensitive_health",
                    received,
                ),
            )

    def test_daily_reads_synced_rows_without_refetching(self) -> None:
        today = datetime.now(CST).replace(hour=19, minute=0, second=0, microsecond=0)
        iso = today.date().isoformat()
        self._insert(
            "steps-1",
            "health.steps_30d",
            today,
            {
                "date": iso,
                "steps": 4073,
                "distance_meters": 2910,
                "active_calories_kcal": 240,
            },
        )
        self._insert(
            "calories-1",
            "health.active_calories_daily",
            today,
            {"date": iso, "active_calories_kcal": 240},
        )
        self._insert(
            "activity-1",
            "health.activity_minutes_daily",
            today,
            {"date": iso, "activity_minutes": 0},
        )
        self._insert(
            "sleep-1",
            "health.sleep_session",
            today,
            {
                "starts_at": int((today - timedelta(hours=8)).timestamp()),
                "ends_at": int((today - timedelta(hours=1)).timestamp()),
                "duration_minutes": 420,
                "sleep_score": 84,
            },
        )

        payload = health_mcp.health_daily(7)

        row = payload["days"][-1]
        self.assertEqual(iso, row["date"])
        self.assertEqual(4073, row["steps"])
        self.assertEqual(2.91, row["distance_km"])
        self.assertEqual(240, row["active_calories_kcal"])
        self.assertEqual(0, row["activity_minutes"])
        self.assertEqual(420, row["sleep_minutes"])
        self.assertEqual(
            "octop-server:mobile_events.xiaomi_health",
            payload["source"],
        )
        self.assertEqual("fresh", payload["last_sync"]["status"])

    def test_latest_update_wins_and_other_agents_are_excluded(self) -> None:
        today = datetime.now(CST).replace(hour=19, minute=0, second=0, microsecond=0)
        iso = today.date().isoformat()
        self._insert(
            "steps-old",
            "health.steps_30d",
            today,
            {"date": iso, "steps": 2911},
            observed_at=today - timedelta(hours=6),
        )
        self._insert(
            "steps-new",
            "health.steps_30d",
            today,
            {"date": iso, "steps": 4073},
            observed_at=today,
        )
        self._insert(
            "steps-other",
            "health.steps_30d",
            today,
            {"date": iso, "steps": 9999},
            agent_id="OTHER1",
            user_id=3,
        )

        payload = health_mcp.health_daily(7)

        self.assertEqual(4073, payload["days"][-1]["steps"])

    def test_workouts_respect_window_and_scope(self) -> None:
        today = datetime.now(CST).replace(hour=19, minute=0, second=0, microsecond=0)
        self._insert(
            "workout-1",
            "health.exercise_session",
            today,
            {
                "starts_at": int((today - timedelta(hours=12)).timestamp()),
                "ends_at": int((today - timedelta(hours=11, minutes=30)).timestamp()),
                "duration_minutes": 30,
                "exercise_type_name": "elliptical_trainer",
                "calories_kcal": 264,
                "average_heart_rate_bpm": 117,
                "max_heart_rate_bpm": 129,
                "total_steps": 1912,
            },
        )
        self._insert(
            "workout-old",
            "health.exercise_session",
            today - timedelta(days=40),
            {
                "starts_at": int((today - timedelta(days=40)).timestamp()),
                "ends_at": int((today - timedelta(days=40)).timestamp()) + 1800,
                "duration_minutes": 30,
                "exercise_type_name": "walking",
            },
        )

        payload = health_mcp.health_workouts(30)

        self.assertEqual(1, payload["count"])
        self.assertEqual("elliptical_trainer", payload["workouts"][0]["type"])
        self.assertEqual(30, payload["workouts"][0]["duration_minutes"])

    def test_snapshot_summarises_daily_and_workouts(self) -> None:
        today = datetime.now(CST).replace(hour=19, minute=0, second=0, microsecond=0)
        for offset in range(3):
            day = today - timedelta(days=offset)
            self._insert(
                f"steps-{offset}",
                "health.steps_30d",
                day,
                {"date": day.date().isoformat(), "steps": 4000 + offset * 1000},
            )
        self._insert(
            "workout-1",
            "health.exercise_session",
            today,
            {
                "starts_at": int(today.timestamp()) - 7200,
                "ends_at": int(today.timestamp()) - 5400,
                "duration_minutes": 30,
                "exercise_type_name": "running",
                "calories_kcal": 300,
            },
        )

        payload = health_mcp.health_snapshot(7)

        self.assertEqual(3, payload["summary"]["steps"]["days"])
        self.assertEqual(15000, payload["summary"]["steps"]["total"])
        self.assertEqual(1, payload["summary"]["workouts"]["count"])
        self.assertEqual(300, payload["summary"]["workouts"]["total_calories_kcal"])
        self.assertEqual(7, payload["range"]["days"])


if __name__ == "__main__":
    unittest.main()

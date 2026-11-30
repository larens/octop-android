"""Read-only MCP over health events already synced by the Octop server.

The Xiaomi cloud sync writes ``mobile_events`` rows with
``source_type='xiaomi_health'``. This server only reads those rows, so a Router
role card can analyse health data without talking to Xiaomi or re-fetching
anything. It never exposes credentials and never writes.
"""

from __future__ import annotations

import json
import os
import sqlite3
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from typing import Any
from zoneinfo import ZoneInfo

from mcp.server.fastmcp import FastMCP


CST = ZoneInfo("Asia/Shanghai")
SOURCE_TYPE = "xiaomi_health"
DEFAULT_DB_PATH = "/opt/octop/octop.db"
MAX_DAYS = 90
STALE_AFTER_MINUTES = 120

mcp = FastMCP("octop-health")


def _db_path() -> Path:
    return Path(os.environ.get("OCTOP_DB_PATH") or DEFAULT_DB_PATH)


def _identity() -> tuple[str, int]:
    agent_id = str(os.environ.get("OCTOP_HEALTH_AGENT_ID") or "").strip()
    raw_user_id = str(os.environ.get("OCTOP_HEALTH_USER_ID") or "").strip()
    if not agent_id or not raw_user_id.isdigit():
        raise RuntimeError(
            "health MCP is not bound to an agent; reinstall the Octop health connector"
        )
    return agent_id, int(raw_user_id)


def _epoch_seconds(value: Any, default: int = 0) -> int:
    try:
        number = int(value)
    except (TypeError, ValueError):
        return default
    if number <= 0:
        return default
    return number // 1000 if number >= 100_000_000_000 else number


def _float(value: Any) -> float | None:
    try:
        parsed = float(value)
    except (TypeError, ValueError):
        return None
    return parsed if parsed >= 0 else None


def _int(value: Any) -> int | None:
    parsed = _float(value)
    return int(parsed) if parsed is not None else None


def _offset_minutes(payload: dict[str, Any]) -> int:
    raw = _int(payload.get("timezone_offset_minutes"))
    if raw is None or not -840 <= raw <= 840:
        return 480
    return raw


def _local_date(payload: dict[str, Any], occurred_at: int) -> date | None:
    raw = payload.get("date")
    if isinstance(raw, str):
        try:
            return date.fromisoformat(raw[:10])
        except ValueError:
            pass
    seconds = _epoch_seconds(occurred_at)
    if seconds <= 0:
        return None
    return datetime.fromtimestamp(
        seconds,
        tz=timezone(timedelta(minutes=_offset_minutes(payload))),
    ).date()


def _event_date(payload: dict[str, Any], occurred_at: int) -> date | None:
    if payload.get("starts_at") and payload.get("ends_at"):
        return _local_date(
            payload,
            _epoch_seconds(payload.get("ends_at"), occurred_at),
        )
    return _local_date(payload, occurred_at)


def _iso(value: int | None) -> str | None:
    seconds = _epoch_seconds(value or 0)
    if seconds <= 0:
        return None
    return datetime.fromtimestamp(seconds, tz=CST).isoformat(timespec="minutes")


def _clamp_days(days: int) -> int:
    try:
        value = int(days)
    except (TypeError, ValueError):
        value = 7
    return max(1, min(value, MAX_DAYS))


def _load_rows(days: int) -> list[dict[str, Any]]:
    agent_id, user_id = _identity()
    since = int(
        (
            datetime.now(CST).replace(hour=0, minute=0, second=0, microsecond=0)
            - timedelta(days=days + 2)
        ).timestamp()
        * 1000
    )
    uri = f"file:{_db_path()}?mode=ro"
    try:
        conn = sqlite3.connect(uri, uri=True, timeout=5)
    except sqlite3.Error as exc:
        raise RuntimeError("health database is unavailable; check the Octop install") from exc
    try:
        conn.row_factory = sqlite3.Row
        rows = conn.execute(
            "SELECT event_type, source_record_id, occurred_at, observed_at, "
            "received_at, payload_json FROM mobile_events "
            "WHERE agent_id = ? AND user_id = ? AND source_type = ? "
            "AND occurred_at >= ?",
            (agent_id, user_id, SOURCE_TYPE, since),
        ).fetchall()
    finally:
        conn.close()
    parsed: list[dict[str, Any]] = []
    for row in rows:
        try:
            payload = json.loads(row["payload_json"] or "{}")
        except (TypeError, json.JSONDecodeError):
            continue
        if not isinstance(payload, dict):
            continue
        parsed.append(
            {
                "event_type": str(row["event_type"] or ""),
                "source_record_id": row["source_record_id"],
                "occurred_at": int(row["occurred_at"] or 0),
                "observed_at": int(row["observed_at"] or 0),
                "received_at": int(row["received_at"] or 0),
                "payload": payload,
            }
        )
    # Apply oldest first so the newest (and cloud-preferred) row wins.
    parsed.sort(
        key=lambda item: (
            item["payload"].get("data_source") == "xiaomi_health_cloud",
            item["observed_at"],
            item["received_at"],
        )
    )
    return parsed


def _last_sync() -> dict[str, Any]:
    agent_id, user_id = _identity()
    uri = f"file:{_db_path()}?mode=ro"
    try:
        conn = sqlite3.connect(uri, uri=True, timeout=5)
    except sqlite3.Error as exc:
        raise RuntimeError("health database is unavailable; check the Octop install") from exc
    try:
        row = conn.execute(
            "SELECT MAX(received_at) FROM mobile_events "
            "WHERE agent_id = ? AND user_id = ? AND source_type = ?",
            (agent_id, user_id, SOURCE_TYPE),
        ).fetchone()
    finally:
        conn.close()
    latest = int(row[0] or 0) if row else 0
    if latest <= 0:
        return {"at": None, "age_minutes": None, "status": "never"}
    age_minutes = max(0, int((datetime.now(CST).timestamp() - latest) // 60))
    return {
        "at": _iso(latest),
        "age_minutes": age_minutes,
        "status": "fresh" if age_minutes <= STALE_AFTER_MINUTES else "delayed",
    }


def _daily_buckets(rows: list[dict[str, Any]]) -> dict[date, dict[str, Any]]:
    buckets: dict[date, dict[str, Any]] = {}
    for row in rows:
        event_type = row["event_type"]
        payload = row["payload"]
        day = _event_date(payload, row["occurred_at"])
        if day is None:
            continue
        bucket = buckets.setdefault(day, {})
        bucket["last_updated"] = max(
            int(bucket.get("last_updated") or 0),
            row["observed_at"],
            row["received_at"] * 1000,
        )
        if event_type == "health.steps_30d":
            bucket["steps"] = _int(payload.get("steps"))
            if payload.get("distance_meters") is not None:
                bucket["distance_meters"] = _int(payload.get("distance_meters"))
            if payload.get("active_calories_kcal") is not None:
                bucket["active_calories_kcal"] = _int(
                    payload.get("active_calories_kcal")
                )
        elif event_type == "health.distance_daily":
            bucket["distance_meters"] = _int(payload.get("distance_meters"))
        elif event_type == "health.active_calories_daily":
            bucket["active_calories_kcal"] = _int(
                payload.get("active_calories_kcal")
            )
        elif event_type == "health.activity_minutes_daily":
            bucket["activity_minutes"] = _int(payload.get("activity_minutes"))
        elif event_type == "health.standing_daily":
            bucket["standing_hours"] = _int(payload.get("stand_hours"))
            bucket["stand_events"] = _int(payload.get("stand_events"))
            bucket["longest_sedentary_minutes"] = _int(
                payload.get("longest_sedentary_minutes")
            )
        elif event_type == "health.floors_daily":
            bucket["floors"] = _int(payload.get("floors"))
        elif event_type == "health.heart_rate_daily":
            bucket["heart_rate_bpm"] = {
                "average": _int(payload.get("average_bpm")),
                "min": _int(payload.get("min_bpm")),
                "max": _int(payload.get("max_bpm")),
                "measurements": _int(payload.get("measurements")),
            }
        elif event_type == "health.resting_heart_rate_daily":
            bucket["resting_heart_rate_bpm"] = {
                "average": _int(payload.get("average_bpm")),
                "min": _int(payload.get("min_bpm")),
                "max": _int(payload.get("max_bpm")),
                "measurements": _int(payload.get("measurements")),
            }
        elif event_type == "health.oxygen_saturation_daily":
            bucket["oxygen_percent"] = {
                "average": _float(payload.get("average_percent")),
                "min": _float(payload.get("min_percent")),
                "measurements": _int(payload.get("measurements")),
            }
        elif event_type == "health.stress_daily":
            bucket["stress_score"] = {
                "average": _int(payload.get("average_score")),
                "min": _int(payload.get("min_score")),
                "max": _int(payload.get("max_score")),
                "measurements": _int(payload.get("measurements")),
            }
        elif event_type == "health.hrv_daily":
            bucket["hrv_ms"] = _float(payload.get("average_ms"))
        elif event_type == "health.sleep_session":
            stages = payload.get("stages_minutes")
            bucket["sleep_minutes"] = _int(payload.get("duration_minutes"))
            bucket["sleep_score"] = _int(payload.get("sleep_score"))
            bucket["sleep_awake_minutes"] = (
                _int(stages.get("awake")) if isinstance(stages, dict) else None
            )
    return buckets


def _daily_payload(rows: list[dict[str, Any]], days: int) -> dict[str, Any]:
    days = _clamp_days(days)
    today = datetime.now(CST).date()
    start = today - timedelta(days=days - 1)
    buckets = _daily_buckets(rows)
    output: list[dict[str, Any]] = []
    for offset in range(days):
        day = start + timedelta(days=offset)
        bucket = dict(buckets.get(day) or {})
        distance = bucket.pop("distance_meters", None)
        updated = bucket.pop("last_updated", None)
        item = {
            "date": day.isoformat(),
            "steps": bucket.pop("steps", None),
            "active_calories_kcal": bucket.pop("active_calories_kcal", None),
            "distance_km": (
                round(distance / 1000, 2) if distance is not None else None
            ),
            "activity_minutes": bucket.pop("activity_minutes", None),
            "standing_hours": bucket.pop("standing_hours", None),
            "stand_events": bucket.pop("stand_events", None),
            "longest_sedentary_minutes": bucket.pop(
                "longest_sedentary_minutes",
                None,
            ),
            "floors": bucket.pop("floors", None),
            "heart_rate_bpm": bucket.pop("heart_rate_bpm", None),
            "resting_heart_rate_bpm": bucket.pop(
                "resting_heart_rate_bpm",
                None,
            ),
            "oxygen_percent": bucket.pop("oxygen_percent", None),
            "stress_score": bucket.pop("stress_score", None),
            "hrv_ms": bucket.pop("hrv_ms", None),
            "sleep_minutes": bucket.pop("sleep_minutes", None),
            "sleep_score": bucket.pop("sleep_score", None),
            "sleep_awake_minutes": bucket.pop("sleep_awake_minutes", None),
            "updated_at": _iso(updated),
        }
        output.append(item)
    missing = [item["date"] for item in output if item["steps"] is None]
    return {
        "range": {
            "start": start.isoformat(),
            "end": today.isoformat(),
            "days": days,
        },
        "days": output,
        "missing_steps_dates": missing[-10:],
    }


def _workout_payload(rows: list[dict[str, Any]], days: int) -> dict[str, Any]:
    days = _clamp_days(days)
    today = datetime.now(CST).date()
    start = today - timedelta(days=days - 1)
    selected: dict[str, dict[str, Any]] = {}
    for row in rows:
        if row["event_type"] != "health.exercise_session":
            continue
        payload = row["payload"]
        starts_at = _epoch_seconds(
            payload.get("starts_at"),
            row["occurred_at"],
        )
        day = _local_date(payload, starts_at * 1000)
        if day is None or not start <= day <= today:
            continue
        key = str(
            row["source_record_id"]
            or f"{starts_at}:{payload.get('duration_minutes')}"
        )
        distance = _float(payload.get("distance_meters"))
        selected[key] = {
            "date": day.isoformat(),
            "started_at": _iso(starts_at),
            "type": str(
                payload.get("exercise_type_name")
                or payload.get("exercise_type")
                or "other_workout"
            ),
            "duration_minutes": _int(payload.get("duration_minutes")),
            "calories_kcal": _int(payload.get("calories_kcal")),
            "average_heart_rate_bpm": _int(
                payload.get("average_heart_rate_bpm")
            ),
            "max_heart_rate_bpm": _int(payload.get("max_heart_rate_bpm")),
            "steps": _int(payload.get("total_steps")),
            "distance_km": round(distance / 1000, 2) if distance else None,
        }
    workouts = sorted(
        selected.values(),
        key=lambda item: item["started_at"] or "",
    )
    return {
        "range": {
            "start": start.isoformat(),
            "end": today.isoformat(),
            "days": days,
        },
        "count": len(workouts),
        "workouts": workouts,
    }


def _metric_stats(values: list[float]) -> dict[str, Any]:
    if not values:
        return {"days": 0, "average": None, "min": None, "max": None, "total": None}
    return {
        "days": len(values),
        "average": round(sum(values) / len(values), 1),
        "min": round(min(values), 1),
        "max": round(max(values), 1),
        "total": round(sum(values), 1),
    }


def _snapshot(rows: list[dict[str, Any]], days: int, workout_days: int = 30) -> dict[str, Any]:
    daily = _daily_payload(rows, days)
    workouts = _workout_payload(rows, workout_days)
    day_rows = daily["days"]

    def values(key: str) -> list[float]:
        return [
            float(item[key])
            for item in day_rows
            if isinstance(item.get(key), (int, float))
        ]

    sleep_values = values("sleep_minutes")
    if sleep_values:
        sleep = _metric_stats(sleep_values)
        sleep["average_hours"] = round(float(sleep["average"] or 0) / 60, 1)
    else:
        sleep = _metric_stats([])
        sleep["average_hours"] = None
    return {
        "source": "octop-server:mobile_events.xiaomi_health",
        "timezone": "Asia/Shanghai",
        "generated_at": datetime.now(CST).isoformat(timespec="minutes"),
        "last_sync": _last_sync(),
        "range": daily["range"],
        "summary": {
            "steps": _metric_stats(values("steps")),
            "active_calories_kcal": _metric_stats(
                values("active_calories_kcal")
            ),
            "distance_km": _metric_stats(values("distance_km")),
            "activity_minutes": _metric_stats(values("activity_minutes")),
            "sleep": sleep,
            "workouts": {
                "count": workouts["count"],
                "total_minutes": sum(
                    workout["duration_minutes"] or 0
                    for workout in workouts["workouts"]
                ),
                "total_calories_kcal": sum(
                    workout["calories_kcal"] or 0
                    for workout in workouts["workouts"]
                ),
            },
        },
        "days": day_rows,
        "missing_steps_dates": daily["missing_steps_dates"],
        "workouts": workouts["workouts"],
    }


@mcp.tool()
def health_snapshot(days: int = 7) -> dict[str, Any]:
    """读取服务端已同步的健康数据快照：每日步数、热量、距离、活动分钟、心率、血氧、睡眠与近 30 天运动记录。"""
    days = _clamp_days(days)
    return _snapshot(_load_rows(max(days, 30)), days)


@mcp.tool()
def health_daily(days: int = 7) -> dict[str, Any]:
    """按天读取服务端已同步的健康指标，缺数据的日子返回 null，不会触发重新拉取。"""
    days = _clamp_days(days)
    payload = _daily_payload(_load_rows(days), days)
    return {
        "source": "octop-server:mobile_events.xiaomi_health",
        "timezone": "Asia/Shanghai",
        "generated_at": datetime.now(CST).isoformat(timespec="minutes"),
        "last_sync": _last_sync(),
        **payload,
    }


@mcp.tool()
def health_workouts(days: int = 30) -> dict[str, Any]:
    """读取服务端已同步的运动记录（类型、时长、热量、心率、步数），按开始时间排序。"""
    days = _clamp_days(days)
    payload = _workout_payload(_load_rows(days), days)
    return {
        "source": "octop-server:mobile_events.xiaomi_health",
        "timezone": "Asia/Shanghai",
        "generated_at": datetime.now(CST).isoformat(timespec="minutes"),
        "last_sync": _last_sync(),
        **payload,
    }


if __name__ == "__main__":
    mcp.run()

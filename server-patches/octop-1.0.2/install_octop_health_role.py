#!/usr/bin/env python3
"""Install the read-only Octop health connector and its Router role card.

The connector reads ``mobile_events`` rows that the Xiaomi cloud sync already
stored. It never calls Xiaomi, so role-card analysis works immediately and does
not trigger a re-fetch. Wiring:

* copy ``octop_health_mcp.py`` into the Octop package;
* add the ``octop-health`` stdio entry to the connector catalog + builder;
* create one user-scoped connector instance with an anonymous credential blob
  that carries the owning agent/user ids;
* attach that connector to the health expert and seed the ``health`` role card.
"""

from __future__ import annotations

import json
import os
import shutil
import time
from pathlib import Path
from typing import Any

from patch_paths import backups_dir, db_path, octop_site

KIND = "octop-health"
DISPLAY_NAME = "Octop 健康数据"
OWNER_AGENT_ID = os.environ.get("OCTOP_HEALTH_AGENT_ID", "18CCXQ").strip()
OWNER_USER_ID = int(os.environ.get("OCTOP_HEALTH_USER_ID", "2"))
EXPERT_AGENT_ID = os.environ.get("OCTOP_HEALTH_EXPERT_AGENT_ID", "6GSDFJ").strip()

HEALTH_TOOLS = ["health_snapshot", "health_daily", "health_workouts"]

CATALOG_ENTRY: dict[str, Any] = {
    "kind": KIND,
    "name": {"en": "Octop Health Data", "zh": "Octop 健康数据"},
    "description": {
        "en": "Read-only analysis of health data already synced by the server",
        "zh": "只读读取服务端已同步的小米健康数据，不重新拉取、不登录小米",
    },
    "auth_kind": "anonymous",
    "doc_url": "https://health.mi.com/",
    "icon": "mcp",
    "color": "#e11d48",
    "phase": "available",
    "mcp_mode": "stdio",
    "category": "professional",
    "guide_url": "https://health.mi.com/",
    "auth_hint": {
        "en": "Server-side data only; steps, calories, workouts, heart rate, oxygen and sleep",
        "zh": "仅读取服务端已同步的数据：步数、热量、运动、心率、血氧与睡眠",
    },
    "allowed_tools": HEALTH_TOOLS,
}

ROLE_CARD: dict[str, Any] = {
    "display_name": "健康数据分析",
    "scope": (
        "只读读取服务端已同步的小米健康数据（步数、活动热量、距离、"
        "中高强度活动、站立、心率、血氧、睡眠与运动记录），做趋势与"
        "生活方式分析；不重新登录小米，也不触发同步。"
    ),
    "mcp_servers": [KIND],
    "mcp_tools": {KIND: HEALTH_TOOLS},
    "forbidden": [
        "修改或删除健康数据",
        "重新登录小米或触发健康数据拉取",
        "诊断疾病、开药或给出用药建议",
        "发送消息或产生其他副作用",
    ],
    "output_contract": (
        "数据范围与最后同步时间 → 关键发现（对照近 7/28 天）→ "
        "2-3 条可执行生活建议 → 数据缺口说明。区分事实、推断与未知；"
        "不做医疗诊断。"
    ),
}

HEALTH_PROMPT_MARKER = "【服务端健康数据】"
HEALTH_PROMPT = (
    f"\n\n{HEALTH_PROMPT_MARKER}\n"
    "- 用户的小米健康数据已由服务端同步；用 octop_health 的 "
    "health_snapshot / health_daily / health_workouts 读取，不要重新登录小米或触发同步。\n"
    "- 先说明数据范围和最后同步时间；缺失的日期就说尚未同步，不要猜。\n"
    "- 只做生活方式建议，不做医疗诊断；出现胸痛、明显气促、晕厥等红旗症状时建议就医。\n"
)

HEALTH_DESCRIPTION = "可读取服务端已同步的小米健康数据（步数/热量/距离/心率/血氧/睡眠/运动）做只读分析。"

STDIO_RAISE = '    raise ValueError(f"unsupported stdio connector kind: {entry.kind}")'
STDIO_PATCHED = '''    if entry.kind == "octop-health":
        import sys

        spec = {
            "transport": "stdio",
            "command": sys.executable,
            "args": ["-m", "octop.infra.connectors.octop_health_mcp"],
            "env": {
                "OCTOP_DB_PATH": str(
                    creds.get("db_path")
                    or os.environ.get("OCTOP_DB_PATH")
                    or "/opt/octop/octop.db"
                ),
                "OCTOP_HEALTH_AGENT_ID": str(creds.get("agent_id") or ""),
                "OCTOP_HEALTH_USER_ID": str(creds.get("user_id") or ""),
            },
        }
        if entry.allowed_tools is not None:
            spec["allowed_tools"] = list(entry.allowed_tools)
        return spec
    raise ValueError(f"unsupported stdio connector kind: {entry.kind}")'''


def patch_builder_source(source: str) -> str:
    if 'if entry.kind == "octop-health":' in source:
        return source
    if STDIO_RAISE not in source:
        raise ValueError("Octop 1.0.2 stdio builder anchor not found")
    return source.replace(STDIO_RAISE, STDIO_PATCHED, 1)


def merge_catalog(payload: dict[str, Any]) -> dict[str, Any]:
    output = json.loads(json.dumps(payload))
    rows = output.get("connectors")
    if not isinstance(rows, list):
        raise ValueError("catalog.json must contain a connectors array")
    rows = [row for row in rows if not (isinstance(row, dict) and row.get("kind") == KIND)]
    rows.append(json.loads(json.dumps(CATALOG_ENTRY)))
    output["connectors"] = rows
    return output


def _write_if_changed(path: Path, content: str, backup: Path) -> bool:
    current = path.read_text(encoding="utf-8") if path.exists() else None
    if current == content:
        return False
    backup.mkdir(parents=True, exist_ok=True)
    if path.exists():
        shutil.copy2(path, backup / path.name)
    temporary = path.with_name(f".{path.name}.tmp-{os.getpid()}")
    temporary.write_text(content, encoding="utf-8")
    os.replace(temporary, path)
    return True


def _connector_config() -> str:
    return json.dumps(
        {
            "description": "只读读取服务端已同步的小米健康数据",
            "default_open": False,
        },
        ensure_ascii=False,
        sort_keys=True,
    )


def install_connector(pool: Any) -> tuple[str, str]:
    from octop.infra.connectors.crypto import encrypt_credentials
    from octop.infra.db.repos.secrets import SecretRepo
    from octop.infra.utils.ulid import new_ulid

    with pool.connect() as conn:
        owner = conn.execute(
            "SELECT user_id FROM agents WHERE agent_id = ?",
            (OWNER_AGENT_ID,),
        ).fetchone()
        expert = conn.execute(
            "SELECT user_id FROM agents WHERE agent_id = ?",
            (EXPERT_AGENT_ID,),
        ).fetchone()
        existing = conn.execute(
            "SELECT instance_id, mcp_server_name FROM connectors "
            "WHERE user_id = ? AND kind = ?",
            (OWNER_USER_ID, KIND),
        ).fetchone()
    if owner is None or int(owner["user_id"]) != OWNER_USER_ID:
        raise SystemExit(
            f"owner agent {OWNER_AGENT_ID} is missing or belongs to another user"
        )
    if expert is None or int(expert["user_id"]) != OWNER_USER_ID:
        raise SystemExit(
            f"health expert {EXPERT_AGENT_ID} is missing or belongs to another user"
        )
    if existing is None:
        instance_id = new_ulid()
        server_name = f"{KIND}__{instance_id}"
    else:
        instance_id = str(existing["instance_id"])
        server_name = str(existing["mcp_server_name"])
    blob = encrypt_credentials(
        SecretRepo(pool),
        {
            "anonymous": True,
            "instance_id": instance_id,
            "agent_id": OWNER_AGENT_ID,
            "user_id": OWNER_USER_ID,
            "db_path": str(db_path()),
        },
    )
    now = int(time.time())
    with pool.transaction() as conn:
        if existing is None:
            conn.execute(
                "INSERT INTO connectors("
                "instance_id, user_id, kind, display_name, status, shared, "
                "mcp_server_name, credential_blob, config_json, created_at, updated_at"
                ") VALUES (?, ?, ?, ?, 'active', 0, ?, ?, ?, ?, ?)",
                (
                    instance_id,
                    OWNER_USER_ID,
                    KIND,
                    DISPLAY_NAME,
                    server_name,
                    blob,
                    _connector_config(),
                    now,
                    now,
                ),
            )
        else:
            conn.execute(
                "UPDATE connectors SET status = 'active', credential_blob = ?, "
                "config_json = ?, updated_at = ? WHERE instance_id = ?",
                (blob, _connector_config(), now, instance_id),
            )
    return instance_id, server_name


def attach_to_expert(pool: Any, server_name: str) -> None:
    with pool.connect() as conn:
        row = conn.execute(
            "SELECT description, system_prompt, mcp_servers FROM agents "
            "WHERE agent_id = ?",
            (EXPERT_AGENT_ID,),
        ).fetchone()
    if row is None:
        raise SystemExit(f"health expert {EXPERT_AGENT_ID} not found")
    try:
        servers = json.loads(row["mcp_servers"] or "[]")
    except (TypeError, ValueError):
        servers = []
    if not isinstance(servers, list):
        servers = []
    if server_name not in servers:
        servers.append(server_name)
    description = str(row["description"] or "").strip()
    if HEALTH_DESCRIPTION not in description:
        description = f"{description}\n{HEALTH_DESCRIPTION}".strip()
    prompt = str(row["system_prompt"] or "")
    if HEALTH_PROMPT_MARKER not in prompt:
        prompt = f"{prompt.rstrip()}{HEALTH_PROMPT}".strip()
    with pool.transaction() as conn:
        conn.execute(
            "UPDATE agents SET description = ?, system_prompt = ?, "
            "mcp_servers = ?, updated_at = ? WHERE agent_id = ?",
            (
                description,
                prompt,
                json.dumps(servers, ensure_ascii=False),
                int(time.time()),
                EXPERT_AGENT_ID,
            ),
        )


def seed_role_card(pool: Any) -> dict[str, Any]:
    with pool.connect() as conn:
        rows = conn.execute(
            "SELECT key, value FROM settings WHERE key IN (?, ?)",
            ("router.butler.role_cards", "router.butler.experts"),
        ).fetchall()
    settings = {str(row["key"]): str(row["value"]) for row in rows}
    try:
        cards = json.loads(settings.get("router.butler.role_cards") or "{}")
    except ValueError:
        cards = {}
    if not isinstance(cards, dict):
        cards = {}
    try:
        experts = json.loads(settings.get("router.butler.experts") or "{}")
    except ValueError:
        experts = {}
    if not isinstance(experts, dict):
        experts = {}
    cards["health"] = {
        **json.loads(json.dumps(ROLE_CARD)),
        "agent_id": EXPERT_AGENT_ID,
        "allowed_sources": [],
        "allowed_tools": [],
        "default_model": None,
        "workspace": None,
    }
    experts["health"] = EXPERT_AGENT_ID
    with pool.transaction() as conn:
        conn.execute(
            "INSERT INTO settings(key, value) VALUES(?, ?) "
            "ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            (
                "router.butler.role_cards",
                json.dumps(cards, ensure_ascii=False, sort_keys=True, separators=(",", ":")),
            ),
        )
        conn.execute(
            "INSERT INTO settings(key, value) VALUES(?, ?) "
            "ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            (
                "router.butler.experts",
                json.dumps(experts, ensure_ascii=False, sort_keys=True, separators=(",", ":")),
            ),
        )
    return cards["health"]


def install() -> list[Path]:
    from octop.infra.db.pool import SqlitePool

    site = octop_site()
    catalog_json_path = site / "infra/connectors/catalog.json"
    builder_path = site / "infra/connectors/builder.py"
    module_source = Path(__file__).with_name("octop_health_mcp.py")
    module_target = site / "infra/connectors/octop_health_mcp.py"
    backup = backups_dir() / f"octop-health-{time.strftime('%Y%m%d-%H%M%S')}"
    changed: list[Path] = []

    catalog_text = json.dumps(
        merge_catalog(json.loads(catalog_json_path.read_text(encoding="utf-8"))),
        ensure_ascii=False,
        indent=2,
        sort_keys=True,
    )
    if _write_if_changed(catalog_json_path, catalog_text + "\n", backup):
        changed.append(catalog_json_path)
    builder_source = builder_path.read_text(encoding="utf-8")
    builder_text = patch_builder_source(builder_source)
    if _write_if_changed(builder_path, builder_text, backup):
        changed.append(builder_path)
    module_text = module_source.read_text(encoding="utf-8")
    if _write_if_changed(module_target, module_text, backup):
        changed.append(module_target)

    pool = SqlitePool(db_path())
    try:
        instance_id, server_name = install_connector(pool)
        attach_to_expert(pool, server_name)
        card = seed_role_card(pool)
    finally:
        pool.close()
    print(
        f"connector={KIND} instance={instance_id} server={server_name} "
        f"expert={EXPERT_AGENT_ID} role=health"
    )
    print(f"role card: {card['display_name']} -> {card['agent_id']}")
    print(f"changed files: {', '.join(str(path) for path in changed) or 'none'}")
    return changed


if __name__ == "__main__":
    install()

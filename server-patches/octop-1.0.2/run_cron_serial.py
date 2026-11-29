#!/usr/bin/env python3
"""Run a fixed list of Octop cron jobs serially and report their final state."""

from __future__ import annotations

import asyncio
import json
import sqlite3
import sys

from octop.cli.repl.embedded_session import embedded_runtime


def _rows(path: str) -> list[dict[str, object]]:
    with sqlite3.connect(f"file:{path}?mode=ro", uri=True) as conn:
        conn.row_factory = sqlite3.Row
        return [dict(row) for row in conn.execute("SELECT * FROM cron_jobs")]


async def main() -> int:
    if len(sys.argv) < 3:
        print("usage: run_cron_serial.py DB_PATH CRON_ID [CRON_ID ...]", file=sys.stderr)
        return 2
    db_path, cron_ids = sys.argv[1], sys.argv[2:]
    results: list[dict[str, object]] = []
    async with embedded_runtime() as server:
        manager = server.app_runtime.cron_manager
        for cron_id in cron_ids:
            print(f"START {cron_id}", flush=True)
            try:
                await manager.run_now(cron_id, wait=True)
            except Exception as exc:
                print(f"FAILED {cron_id}: {type(exc).__name__}: {exc}", flush=True)
            row = next((item for item in _rows(db_path) if item.get("cron_id") == cron_id), None)
            if row is None:
                results.append({"cron_id": cron_id, "missing": True})
                continue
            result = {
                "cron_id": cron_id,
                "name": row.get("name"),
                "enabled": row.get("enabled"),
                "last_status": row.get("last_status"),
                "last_error": row.get("last_error"),
                "last_run_at": row.get("last_run_at"),
            }
            results.append(result)
            print(json.dumps(result, ensure_ascii=False), flush=True)
    print("RESULTS " + json.dumps(results, ensure_ascii=False), flush=True)
    return 0 if all(item.get("last_status") == "ok" for item in results) else 1


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))

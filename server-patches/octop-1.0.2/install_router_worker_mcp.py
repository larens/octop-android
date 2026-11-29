#!/usr/bin/env python3
"""Allow read-only Router Workers to use their role's MCP tools.

Workers keep Ask mode (read-only builtins).  This patch only stops the Ask
overlay from clearing the explicit MCP list, and adds the worker's allowlisted
tool names to Ask mode's extra-read set.
"""

from __future__ import annotations

import shutil
import time
from pathlib import Path

from patch_paths import backups_dir, octop_site

CONVERSATION_MARKER = 'configurable.get("octop_worker") is True'
WORKER_FLAG_MARKER = 'request_config["octop_worker"] = True'

CM_OLD = '''\
    if mode in ("ask", "plan"):
        configurable[CONFIG_EXTRA_READ_KEY] = list(HOST_READ_TOOLS)
        request["skills"] = []
        request["mcp_servers"] = []
        configurable["skills"] = []
        configurable["mcp_servers"] = []
        configurable.pop("mcp_use_default", None)
'''

CM_NEW = '''\
    if mode in ("ask", "plan"):
        worker_mode = configurable.get("octop_worker") is True
        extra_read = list(HOST_READ_TOOLS)
        if worker_mode:
            raw_worker_tools = configurable.get("octop_worker_allowed_tools")
            if isinstance(raw_worker_tools, list):
                for raw_name in raw_worker_tools:
                    name = str(raw_name or "").strip()
                    if name and name not in extra_read:
                        extra_read.append(name)
        configurable[CONFIG_EXTRA_READ_KEY] = extra_read
        request["skills"] = []
        configurable["skills"] = []
        if not worker_mode:
            request["mcp_servers"] = []
            configurable["mcp_servers"] = []
            configurable.pop("mcp_use_default", None)
'''

ATTACH_OLD = '''\
        if execute_path:
            _overwrite_last_user_text(request, execute_user_message(execute_path, locale))
        self._attach_conversation_mode(request, mode)
'''

ATTACH_NEW = '''\
        if execute_path:
            _overwrite_last_user_text(request, execute_user_message(execute_path, locale))
        worker_turn = bool((meta or {}).get("worker") is True)
        if worker_turn:
            request_config = request.get("configurable")
            if not isinstance(request_config, dict):
                request_config = {}
            request_config["octop_worker"] = True
            role = str((meta or {}).get("worker_role") or "").strip()
            if role:
                request_config["octop_worker_role"] = role
            allowed = (meta or {}).get("worker_allowed_tools")
            if isinstance(allowed, list):
                request_config["octop_worker_allowed_tools"] = [
                    str(name).strip() for name in allowed if str(name).strip()
                ]
            request["configurable"] = request_config
        self._attach_conversation_mode(request, mode)
'''

MODE_OLD = '''\
        if mode in ("ask", "plan") or butler_turn:
            request_config = request.get("configurable")
            if not isinstance(request_config, dict) or request_config.get(
                "octop_cron_delivery"
            ) is not True:
                request.pop("mcp_servers", None)
                request["skills"] = []
        elif mcp_servers:
            request["mcp_servers"] = mcp_servers
'''

MODE_NEW = '''\
        if (mode in ("ask", "plan") and not worker_turn) or butler_turn:
            request_config = request.get("configurable")
            if not isinstance(request_config, dict) or request_config.get(
                "octop_cron_delivery"
            ) is not True:
                request.pop("mcp_servers", None)
                request["skills"] = []
        elif mcp_servers:
            request["mcp_servers"] = mcp_servers
'''

RESOLVE_OLD = '''\
        mcp_servers = await self._resolve_turn_mcp_servers(
            agent_id=agent_id,
            user_id=user_id,
            explicit=explicit_mcp,
            apply_defaults=apply_defaults,
        )
'''

RESOLVE_NEW = '''\
        mcp_servers = await self._resolve_turn_mcp_servers(
            agent_id=agent_id,
            user_id=user_id,
            explicit=explicit_mcp,
            apply_defaults=apply_defaults,
            raise_on_failure=not (meta.get("worker") is True),
        )
'''

REQUEST_OLD = '''\
    configurable["conversation_mode"] = mode
    configurable["skills"] = []
    configurable["mcp_servers"] = []
    configurable.pop("mcp_use_default", None)
'''

REQUEST_NEW = '''\
    configurable["conversation_mode"] = mode
    configurable["skills"] = []
    if configurable.get("octop_worker") is not True:
        configurable["mcp_servers"] = []
        configurable.pop("mcp_use_default", None)
'''


def _replace_once(source: str, old: str, new: str, *, label: str) -> str:
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label} anchor matched {count} times (expected 1)")
    return source.replace(old, new, 1)


def _patch_conversation_mode(source: str) -> str:
    if CONVERSATION_MARKER in source:
        return source
    return _replace_once(source, CM_OLD, CM_NEW, label="conversation_mode")


def _patch_processor(source: str) -> str:
    if WORKER_FLAG_MARKER in source:
        return source
    source = _replace_once(source, ATTACH_OLD, ATTACH_NEW, label="processor-worker")
    source = _replace_once(source, MODE_OLD, MODE_NEW, label="processor-mode")
    return _replace_once(source, RESOLVE_OLD, RESOLVE_NEW, label="processor-mcp")


def _patch_harness_request(source: str) -> str:
    if 'configurable.get("octop_worker") is not True' in source:
        return source
    return _replace_once(source, REQUEST_OLD, REQUEST_NEW, label="harness-request")


def main() -> None:
    site = octop_site()
    targets = {
        site / "infra/agents/conversation_mode.py": _patch_conversation_mode,
        site / "infra/gateway/process/processor.py": _patch_processor,
        site.parent / "octop_harness/request.py": _patch_harness_request,
    }
    timestamp = time.strftime("%Y%m%d-%H%M%S")
    backup = backups_dir() / f"router-worker-mcp-{timestamp}"
    changed: list[Path] = []
    for target, patcher in targets.items():
        source = target.read_text()
        patched = patcher(source)
        if patched == source:
            continue
        if not changed:
            backup.mkdir(parents=True, exist_ok=True)
        shutil.copy2(target, backup / target.name)
        target.write_text(patched)
        changed.append(target)
    if changed:
        print("\n".join(str(path) for path in changed))
    else:
        print("router worker MCP patch already applied")


if __name__ == "__main__":
    main()

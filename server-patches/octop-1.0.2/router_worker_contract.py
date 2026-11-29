"""Structured Worker result contract for Router handoffs.

Workers end their answer with a fenced ``octop-worker-report`` block.  The
block is intentionally optional so older prompts keep working; when it is
missing the task is treated as ``done`` with no evidence.
"""

from __future__ import annotations

import json
import re
from collections.abc import Mapping
from typing import Any

REPORT_FENCE = "octop-worker-report"
WORKER_OUTCOMES = frozenset({"done", "pass", "need_peer"})

_FENCED_RE = re.compile(
    rf"```(?:[ \t]*{re.escape(REPORT_FENCE)}[ \t]*)\n(.*?)```",
    re.DOTALL | re.IGNORECASE,
)
_JSON_FENCE_RE = re.compile(r"```(?:json)?\s*\n(.*?)```", re.DOTALL | re.IGNORECASE)


def _clip(value: Any, limit: int) -> str:
    text = " ".join(str(value or "").split())
    return text if len(text) <= limit else text[: limit - 3].rstrip() + "..."


def _string_list(value: Any, *, limit: int = 20) -> list[str]:
    if isinstance(value, str):
        value = [value]
    if not isinstance(value, list):
        return []
    out: list[str] = []
    for raw in value:
        text = _clip(raw, 500)
        if text and text not in out:
            out.append(text)
        if len(out) >= limit:
            break
    return out


def _parse_mapping(raw: str) -> Mapping[str, Any] | None:
    try:
        parsed = json.loads(raw.strip())
    except ValueError:
        return None
    return parsed if isinstance(parsed, Mapping) else None


def _candidate_blocks(text: str) -> list[Mapping[str, Any]]:
    blocks: list[Mapping[str, Any]] = []
    for match in _FENCED_RE.finditer(text):
        parsed = _parse_mapping(match.group(1))
        if parsed is not None:
            blocks.append(parsed)
    for match in _JSON_FENCE_RE.finditer(text):
        parsed = _parse_mapping(match.group(1))
        if parsed is not None and str(parsed.get("status") or "").lower() in WORKER_OUTCOMES:
            blocks.append(parsed)
    return blocks


def _normalize_report(raw: Mapping[str, Any]) -> dict[str, Any]:
    status = _clip(raw.get("status"), 20).lower()
    if status not in WORKER_OUTCOMES:
        status = "done"
    return {
        "status": status,
        "evidence_refs": _string_list(raw.get("evidence_refs")),
        "note": _clip(raw.get("note") or raw.get("summary"), 2_000),
        "next_role": _clip(raw.get("next_role"), 80),
        "reason": _clip(raw.get("reason"), 1_000),
        "objective": _clip(raw.get("objective"), 20_000),
        "title": _clip(raw.get("title"), 200),
    }


def parse_worker_report(text: str) -> dict[str, Any]:
    """Parse the last usable Worker report; never raise on model output."""
    blocks = _candidate_blocks(str(text or ""))
    if not blocks:
        return _normalize_report({})
    return _normalize_report(blocks[-1])


def strip_worker_report(text: str) -> str:
    """Remove the machine-readable report block from user-facing text."""
    cleaned = _FENCED_RE.sub("", str(text or ""))

    def _drop_report_fence(match: re.Match[str]) -> str:
        parsed = _parse_mapping(match.group(1))
        if parsed is not None and str(parsed.get("status") or "").lower() in WORKER_OUTCOMES:
            return ""
        return match.group(0)

    cleaned = _JSON_FENCE_RE.sub(_drop_report_fence, cleaned)
    return cleaned.strip()


def report_from_capsule(capsule: Mapping[str, Any] | None) -> dict[str, Any]:
    """Read a report from a task capsule, tolerating older shapes."""
    raw = capsule if isinstance(capsule, Mapping) else {}
    report = raw.get("worker_report")
    if isinstance(report, Mapping):
        merged = _normalize_report(report)
    else:
        merged = parse_worker_report("")
        status = _clip(raw.get("worker_outcome"), 20).lower()
        if status in WORKER_OUTCOMES:
            merged["status"] = status
        merged["evidence_refs"] = _string_list(raw.get("evidence_refs"))
        merged["note"] = _clip(raw.get("worker_note"), 2_000)
        merged["next_role"] = _clip(raw.get("next_role"), 80)
        merged["reason"] = _clip(raw.get("handoff_reason"), 1_000)
    return merged


def render_worker_contract() -> str:
    return (
        "Before you finish, append one fenced block named "
        f"`{REPORT_FENCE}` with JSON:\n"
        '{"status":"done|pass|need_peer","evidence_refs":["..."],"note":"...",'
        '"next_role":"...","reason":"...","objective":"...","title":"..."}\n'
        "- done: you completed the assigned objective.\n"
        "- pass: you have nothing material to add; the Router should move on.\n"
        "- need_peer: another role must continue; set next_role and reason.\n"
        "evidence_refs must point to something the user can check "
        "(file, URL, task id, message id). Do not invent evidence."
    )


__all__ = [
    "REPORT_FENCE",
    "WORKER_OUTCOMES",
    "parse_worker_report",
    "render_worker_contract",
    "report_from_capsule",
    "strip_worker_report",
]

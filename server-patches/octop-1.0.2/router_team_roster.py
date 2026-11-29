"""Settings-backed Team Roster and role cards for Router dispatch.

The roster is intentionally small: a role maps to one expert Agent and a
short, explicit contract.  It is stored in settings so a self-hosted install
does not need another table or migration just to describe who does what.
"""

from __future__ import annotations

import json
import logging
import os
from collections.abc import Mapping, Sequence
from typing import Any

logger = logging.getLogger(__name__)

EXPERTS_KEY = "router.butler.experts"
ROLE_CARDS_KEY = "router.butler.role_cards"
ROLE_CARDS_ENV = "OCTOP_ROUTER_ROLE_CARDS"

MAX_ROLES = 24
MAX_LIST_ITEMS = 20


def _clip(value: Any, limit: int) -> str:
    text = " ".join(str(value or "").split())
    return text if len(text) <= limit else text[: limit - 3].rstrip() + "..."


def _text_list(value: Any, *, limit: int = 200) -> list[str]:
    if isinstance(value, str):
        value = value.splitlines()
    if not isinstance(value, Sequence) or isinstance(value, (str, bytes)):
        return []
    out: list[str] = []
    for raw in value:
        text = _clip(raw, limit)
        if text and text not in out:
            out.append(text)
        if len(out) >= MAX_LIST_ITEMS:
            break
    return out


def normalize_role_card(raw: Mapping[str, Any]) -> dict[str, Any]:
    """Return a bounded, JSON-safe role card."""
    raw_tools = raw.get("mcp_tools")
    mcp_tools: dict[str, list[str]] = {}
    if isinstance(raw_tools, Mapping):
        for raw_server, raw_names in raw_tools.items():
            server = _clip(raw_server, 120)
            if server:
                mcp_tools[server] = _text_list(raw_names)
    return {
        "agent_id": _clip(raw.get("agent_id"), 200),
        "display_name": _clip(raw.get("display_name"), 80),
        "scope": _clip(raw.get("scope"), 1_000),
        "mcp_servers": _text_list(raw.get("mcp_servers"), limit=120),
        "mcp_tools": mcp_tools,
        "allowed_tools": _text_list(raw.get("allowed_tools")),
        "allowed_sources": _text_list(raw.get("allowed_sources")),
        "forbidden": _text_list(raw.get("forbidden")),
        "output_contract": _clip(raw.get("output_contract"), 2_000),
        "default_model": _clip(raw.get("default_model"), 200) or None,
        "workspace": _clip(raw.get("workspace"), 500) or None,
    }


def _read_json(settings_repo: Any, key: str) -> Any:
    raw = settings_repo.get(key) if settings_repo is not None else None
    if raw is None or not str(raw).strip():
        return None
    try:
        return json.loads(str(raw))
    except ValueError:
        logger.warning("%s is not valid JSON; ignoring", key)
        return None


def load_role_cards(settings_repo: Any = None) -> dict[str, dict[str, Any]]:
    raw = os.environ.get(ROLE_CARDS_ENV)
    parsed: Any
    if raw is not None:
        try:
            parsed = json.loads(raw)
        except ValueError:
            logger.warning("%s is not valid JSON; ignoring", ROLE_CARDS_ENV)
            parsed = None
    else:
        parsed = _read_json(settings_repo, ROLE_CARDS_KEY)
    if not isinstance(parsed, Mapping):
        return {}
    cards: dict[str, dict[str, Any]] = {}
    for role, card in parsed.items():
        key = _clip(role, 80)
        if not key or not isinstance(card, Mapping):
            continue
        cards[key] = normalize_role_card(card)
        if len(cards) >= MAX_ROLES:
            break
    return cards


def save_role_cards(settings_repo: Any, cards: Mapping[str, Mapping[str, Any]]) -> dict[str, dict[str, Any]]:
    if settings_repo is None:
        raise RuntimeError("settings repository is required for the team roster")
    normalized: dict[str, dict[str, Any]] = {}
    for role, card in cards.items():
        key = _clip(role, 80)
        if not key:
            raise ValueError("role key is required")
        normalized[key] = normalize_role_card(card)
    if len(normalized) > MAX_ROLES:
        raise ValueError(f"team roster supports at most {MAX_ROLES} roles")
    settings_repo.set(
        ROLE_CARDS_KEY,
        json.dumps(normalized, ensure_ascii=False, sort_keys=True, separators=(",", ":")),
    )
    return normalized


def load_roster(settings_repo: Any = None) -> dict[str, dict[str, Any]]:
    """Merge the legacy ``experts`` map with role cards.

    ``router.butler.experts`` stays the source of truth for role -> Agent so
    existing installs keep working.  Role cards add the human-facing contract.
    """
    from octop.infra.agents.butler import butler_settings

    experts = butler_settings(settings_repo).get("experts") or {}
    cards = load_role_cards(settings_repo)
    roster: dict[str, dict[str, Any]] = {}
    for role, agent_id in experts.items():
        card = dict(cards.get(role) or {})
        if not card.get("agent_id"):
            card["agent_id"] = agent_id
        roster[str(role)] = normalize_role_card(card)
    for role, card in cards.items():
        if role not in roster:
            roster[role] = card
    return roster


def resolve_role(settings_repo: Any, role: str) -> dict[str, Any] | None:
    key = _clip(role, 80)
    if not key:
        return None
    return load_roster(settings_repo).get(key)


def render_role_contract(card: Mapping[str, Any] | None) -> str:
    if not card:
        return ""
    lines: list[str] = []
    if card.get("display_name"):
        lines.append(f"Role: {card['display_name']}")
    if card.get("scope"):
        lines.append(f"Scope: {card['scope']}")
    if card.get("mcp_servers"):
        lines.append("MCP servers: " + ", ".join(card["mcp_servers"]))
    if card.get("mcp_tools"):
        for server, tools in card["mcp_tools"].items():
            lines.append(f"MCP tools ({server}): " + ", ".join(tools))
    if card.get("allowed_tools"):
        lines.append("Allowed tools: " + ", ".join(card["allowed_tools"]))
    if card.get("allowed_sources"):
        lines.append("Allowed sources: " + "; ".join(card["allowed_sources"]))
    if card.get("forbidden"):
        lines.append("Must not: " + "; ".join(card["forbidden"]))
    if card.get("output_contract"):
        lines.append(f"Output contract: {card['output_contract']}")
    if card.get("default_model"):
        lines.append(f"Default model: {card['default_model']}")
    if card.get("workspace"):
        lines.append(f"Workspace: {card['workspace']}")
    return "\n".join(lines)


__all__ = [
    "EXPERTS_KEY",
    "ROLE_CARDS_KEY",
    "load_role_cards",
    "load_roster",
    "normalize_role_card",
    "render_role_contract",
    "resolve_role",
    "save_role_cards",
]

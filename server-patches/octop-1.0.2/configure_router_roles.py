#!/usr/bin/env python3
"""Seed Router role cards and the two read-only expert agents.

Existing ``router.butler.experts`` stays the source of truth for role -> Agent.
This script only fills in the role contract, read-only MCP surface, and the
expert prompts; it never grants write tools.
"""

from __future__ import annotations

import json
import os
import sqlite3
import time
from pathlib import Path

DB_PATH = Path(os.environ.get("OCTOP_DB_PATH", "/opt/octop/octop.db"))

STOCK_TOOLS = [
    "search",
    "get_a_share_quotes",
    "get_a_share_simple_quotes",
    "get_today_timeline",
    "get_history_kline",
    "get_minute_kline",
    "get_fund_quotes",
    "get_fund_nav_history",
    "get_global_futures_spot",
    "get_global_futures_kline",
    "get_futures_kline",
    "is_trading_day",
    "get_market_status",
]
RAIL_TOOLS = [
    "get-current-date",
    "get-stations-code-in-city",
    "get-station-code-of-citys",
    "get-station-code-by-names",
    "get-station-by-telecode",
    "get-tickets",
    "get-interline-tickets",
    "get-train-route-stations",
]
WEATHER_TOOLS = [
    "get_realtime_weather",
    "get_hourly_forecast",
    "get_weekly_forecast",
    "get_historical_weather",
    "get_weather_alerts",
]
HOLIDAY_TOOLS = ["get_china_holidays", "is_china_workday"]
ANTV_TOOLS = [
    "generate_area_chart",
    "generate_bar_chart",
    "generate_boxplot_chart",
    "generate_column_chart",
    "generate_district_map",
    "generate_dual_axes_chart",
    "generate_fishbone_diagram",
    "generate_flow_diagram",
    "generate_funnel_chart",
    "generate_histogram_chart",
    "generate_line_chart",
    "generate_liquid_chart",
    "generate_mind_map",
    "generate_network_graph",
    "generate_organization_chart",
    "generate_path_map",
    "generate_pie_chart",
    "generate_pin_map",
    "generate_radar_chart",
    "generate_sankey_chart",
    "generate_scatter_chart",
    "generate_treemap_chart",
    "generate_venn_chart",
    "generate_violin_chart",
    "generate_waterfall_chart",
    "generate_word_cloud_chart",
    "generate_spreadsheet",
]

ROLE_CARDS = {
    "research": {
        "display_name": "调研专家",
        "scope": "只读调研、事实核查与公开信息查询：新闻、行情、天气、节假日、铁路与邮件检索。",
        "mcp_servers": [
            "tencent-news",
            "stock-market",
            "china-holidays",
            "caiyun-weather",
            "railway-12306",
            "qq-mail",
        ],
        "mcp_tools": {
            "tencent-news": ["search_news"],
            "stock-market": STOCK_TOOLS,
            "china-holidays": HOLIDAY_TOOLS,
            "caiyun-weather": WEATHER_TOOLS,
            "railway-12306": RAIL_TOOLS,
            "qq-mail": ["search_emails", "read_email"],
        },
        "forbidden": [
            "发送邮件或消息",
            "下单、支付或购票",
            "修改日历、文件或记忆",
            "编造未核实的事实",
        ],
        "output_contract": (
            "结论摘要 → 关键证据（来源与时间，3-8 条）→ 风险与不确定性。"
            "无法核实的内容必须标注“未核实”。"
        ),
    },
    "analysis": {
        "display_name": "分析专家",
        "scope": "基于上游证据做归纳、对比、量化分析与图表表达，只读，不引入新事实。",
        "mcp_servers": [
            "stock-market",
            "china-holidays",
            "caiyun-weather",
            "antv-chart",
        ],
        "mcp_tools": {
            "stock-market": STOCK_TOOLS,
            "china-holidays": HOLIDAY_TOOLS,
            "caiyun-weather": WEATHER_TOOLS,
            "antv-chart": ANTV_TOOLS,
        },
        "forbidden": [
            "引入上游未提供的结论",
            "发送邮件或消息",
            "下单、支付或购票",
            "修改日历、文件或记忆",
        ],
        "output_contract": (
            "结论 → 依据（对应上游证据）→ 图表/表格说明（如有）→ 可选建议。"
            "明确区分事实、推断与未知。"
        ),
    },
}

AGENT_PROMPTS = {
    "research": {
        "name": "调研专家",
        "description": "Router 只读调研 Worker：联网检索、事实核查与来源取证。",
        "prompt": (
            "你是 Octop 调研专家，负责只读调研与事实核查。\n"
            "- 先界定问题，再检索；优先使用新闻、行情、天气、节假日、铁路与邮件检索等已授权工具，也可使用内置网页搜索。\n"
            "- 每条关键结论给出证据：来源名称、链接或数据时间；无法核实就写“未核实”。\n"
            "- 不发送消息或邮件，不下单、不支付、不购票，不修改日历、文件或记忆。\n"
            "- 遇到必须产生副作用的步骤，停止并说明应交回主会话处理。\n"
            "- 输出：结论摘要 → 关键证据（3-8 条）→ 风险与不确定性。中文，简洁。"
        ),
    },
    "analysis": {
        "name": "分析专家",
        "description": "Router 只读分析 Worker：证据归纳、对比、量化分析与图表。",
        "prompt": (
            "你是 Octop 分析专家，负责基于上游证据做归纳、对比和可视化。\n"
            "- 只使用已提供的事实与授权只读工具，不引入未经验证的新事实。\n"
            "- 需要图表时使用 AntV 图表工具；需要行情、节假日或天气时使用只读查询。\n"
            "- 不发送消息或邮件，不下单、不支付、不购票，不修改日历、文件或记忆。\n"
            "- 明确区分事实、推断与未知；证据不足时直接说明。\n"
            "- 输出：结论 → 依据 → 图表/表格说明（如有）→ 可选建议。中文，简洁。"
        ),
    },
}


def _experts(conn: sqlite3.Connection) -> dict[str, str]:
    row = conn.execute(
        "SELECT value FROM settings WHERE key = 'router.butler.experts'"
    ).fetchone()
    if row is None:
        return {}
    try:
        parsed = json.loads(row[0])
    except (TypeError, ValueError):
        return {}
    return {
        str(role): str(agent_id)
        for role, agent_id in parsed.items()
        if str(role).strip() and str(agent_id).strip()
    } if isinstance(parsed, dict) else {}


def _existing_role_cards(conn: sqlite3.Connection) -> dict[str, dict]:
    row = conn.execute(
        "SELECT value FROM settings WHERE key = 'router.butler.role_cards'"
    ).fetchone()
    if row is None:
        return {}
    try:
        parsed = json.loads(row[0])
    except (TypeError, ValueError):
        return {}
    return parsed if isinstance(parsed, dict) else {}


def main() -> None:
    if not DB_PATH.exists():
        raise SystemExit(f"database not found: {DB_PATH}")
    now = int(time.time())
    with sqlite3.connect(DB_PATH) as conn:
        experts = _experts(conn)
        # Keep role cards owned by other installers (for example ``health``)
        # instead of dropping them on a re-run.
        cards = {
            **_existing_role_cards(conn),
            **json.loads(json.dumps(ROLE_CARDS, ensure_ascii=False)),
        }
        for role, card in ROLE_CARDS.items():
            agent_id = experts.get(role, "")
            if not agent_id:
                raise SystemExit(f"router.butler.experts has no agent for role {role}")
            cards[role] = {**card, "agent_id": agent_id}
            agent = AGENT_PROMPTS[role]
            conn.execute(
                "UPDATE agents SET name = ?, description = ?, system_prompt = ?, "
                "updated_at = ? WHERE agent_id = ?",
                (agent["name"], agent["description"], agent["prompt"], now, agent_id),
            )
        conn.execute(
            "INSERT INTO settings(key, value) VALUES(?, ?) "
            "ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            (
                "router.butler.role_cards",
                json.dumps(cards, ensure_ascii=False, sort_keys=True, separators=(",", ":")),
            ),
        )
        conn.commit()
        for role in ROLE_CARDS:
            print(f"{role} -> {cards[role]['agent_id']} ({cards[role]['display_name']})")
        print(f"role cards: {len(cards)} (preserved {len(cards) - len(ROLE_CARDS)})")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Tests for Router acceptance, role cards, and Worker handoffs."""

from __future__ import annotations

import json
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace

from octop.infra.conversation.service import (
    ConversationService,
    InvalidTransitionError,
    RouterPhase0Error,
)
from octop.infra.db.migrate import run_migrations
from octop.infra.db.pool import SqlitePool
from octop.infra.db.repos.agents import AgentRepo
from octop.infra.db.repos.users import UserRepo
from router_phase0_budget import RouterBudgetGate
from router_phase35_plans import DispatchPlanService
from router_phase3_orchestrator import _resolve_role_mcp
from router_team_roster import (
    load_roster,
    render_role_contract,
    save_role_cards,
)
from router_worker_contract import (
    parse_worker_report,
    render_worker_contract,
    report_from_capsule,
    strip_worker_report,
)


class MemorySettings:
    def __init__(self, values: dict[str, str] | None = None) -> None:
        self.values = dict(values or {})

    def get(self, key: str) -> str | None:
        return self.values.get(key)

    def set(self, key: str, value: str) -> None:
        self.values[key] = value


class WorkerContractTest(unittest.TestCase):
    def test_parses_fenced_report_and_strips_it(self) -> None:
        text = (
            "城市 A 明天有雨。\n\n"
            "```octop-worker-report\n"
            '{"status":"need_peer","evidence_refs":["https://example.com/weather"],'
            '"note":"需要分析员对比","next_role":"analysis","reason":"需要跨城市对比",'
            '"title":"天气对比","objective":"对比两个城市"}\n'
            "```\n"
        )
        report = parse_worker_report(text)

        self.assertEqual(report["status"], "need_peer")
        self.assertEqual(report["next_role"], "analysis")
        self.assertEqual(report["evidence_refs"], ["https://example.com/weather"])
        self.assertEqual(strip_worker_report(text), "城市 A 明天有雨。")
        self.assertIn("octop-worker-report", render_worker_contract())

    def test_missing_or_invalid_report_falls_back_to_done(self) -> None:
        self.assertEqual(parse_worker_report("plain answer")["status"], "done")
        self.assertEqual(
            parse_worker_report('```json\n{"status":"wild"}\n```')["status"],
            "done",
        )

    def test_json_fence_report_is_parsed_and_hidden(self) -> None:
        text = '结论如下。\n\n```json\n{"status":"pass","note":"无需补充"}\n```\n'

        self.assertEqual(parse_worker_report(text)["status"], "pass")
        self.assertEqual(strip_worker_report(text), "结论如下。")
        self.assertEqual(
            strip_worker_report('示例：\n```json\n{"name":"demo"}\n```'),
            '示例：\n```json\n{"name":"demo"}\n```',
        )

    def test_capsule_fallback_keeps_old_fields(self) -> None:
        report = report_from_capsule(
            {
                "worker_outcome": "need_peer",
                "evidence_refs": ["file:report.md"],
                "next_role": "review",
                "handoff_reason": "needs review",
            }
        )

        self.assertEqual(report["status"], "need_peer")
        self.assertEqual(report["evidence_refs"], ["file:report.md"])
        self.assertEqual(report["next_role"], "review")


class TeamRosterTest(unittest.TestCase):
    def test_roster_merges_experts_and_role_cards(self) -> None:
        settings = MemorySettings(
            {
                "router.butler.mode": "assist",
                "router.butler.agent_id": "butler",
                "router.butler.experts": json.dumps({"research": "agent-a"}),
            }
        )
        save_role_cards(
            settings,
            {
                "research": {
                    "display_name": "调研员",
                    "scope": "只查公开来源",
                    "forbidden": ["不要编造来源"],
                    "output_contract": "结论 + 来源",
                }
            },
        )
        roster = load_roster(settings)

        self.assertEqual(roster["research"]["agent_id"], "agent-a")
        self.assertEqual(roster["research"]["display_name"], "调研员")
        contract = render_role_contract(roster["research"])
        self.assertIn("只查公开来源", contract)
        self.assertIn("不要编造来源", contract)

    def test_role_card_keeps_per_server_read_only_tools(self) -> None:
        settings = MemorySettings(
            {"router.butler.experts": json.dumps({"research": "agent-a"})}
        )
        save_role_cards(
            settings,
            {
                "research": {
                    "display_name": "调研专家",
                    "mcp_servers": ["stock-market", "qq-mail"],
                    "mcp_tools": {
                        "stock-market": ["search", "get_a_share_quotes"],
                        "qq-mail": ["search_emails", "read_email"],
                    },
                }
            },
        )
        card = load_roster(settings)["research"]

        self.assertEqual(card["mcp_servers"], ["stock-market", "qq-mail"])
        self.assertEqual(
            card["mcp_tools"]["qq-mail"], ["search_emails", "read_email"]
        )
        contract = render_role_contract(card)
        self.assertIn("MCP servers: stock-market, qq-mail", contract)
        self.assertIn("MCP tools (qq-mail): search_emails, read_email", contract)

    def test_worker_tool_allowlist_excludes_write_tools(self) -> None:
        rows = [
            SimpleNamespace(
                kind="stock-market",
                mcp_server_name="stock-market__instance",
                status="active",
                has_credentials=True,
            ),
            SimpleNamespace(
                kind="qq-mail",
                mcp_server_name="qq-mail__instance",
                status="active",
                has_credentials=True,
            ),
        ]
        services = SimpleNamespace(
            repos=SimpleNamespace(
                connector_repo=SimpleNamespace(list_visible=lambda _uid: rows)
            )
        )
        card = {
            "mcp_servers": ["stock-market", "qq-mail"],
            "mcp_tools": {
                "stock-market": ["get_a_share_quotes"],
                "qq-mail": ["search_emails", "read_email"],
            },
        }

        servers, allowed = _resolve_role_mcp(services, user_id=2, role_card=card)

        self.assertEqual(
            servers, ["stock-market__instance", "qq-mail__instance"]
        )
        self.assertIn(
            "stock-market__instance_get_a_share_quotes", allowed
        )
        self.assertIn("qq-mail__instance_read_email", allowed)
        self.assertNotIn("qq-mail__instance_send_email", allowed)


class RouterCollaborationTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temp = tempfile.TemporaryDirectory()
        self.db = SqlitePool(Path(self.temp.name) / "octop.db")
        run_migrations(self.db)
        UserRepo(self.db).create(username="alice", password_hash="h", role="user")
        AgentRepo(self.db).create(agent_id="agent-a", user_id=1, name="Agent A")
        AgentRepo(self.db).create(agent_id="agent-b", user_id=1, name="Agent B")
        self.settings = MemorySettings(
            {
                "router.budget.mode": "enforce",
                "router.budget.enforced_surfaces": "worker",
                "router.budget.cost_per_1k_tokens_micros": "1000",
                "router.butler.mode": "assist",
                "router.butler.agent_id": "agent-a",
                "router.butler.experts": json.dumps({"analysis": "agent-b"}),
            }
        )
        self.conversation = ConversationService(self.db)
        self.main = self.conversation.ensure_main_conversation(
            agent_id="agent-a",
            user_id=1,
        )
        gate = RouterBudgetGate(
            self.db,
            self.settings,
            timezone_name="Asia/Shanghai",
            service=self.conversation,
        )
        self.plans = DispatchPlanService(
            self.db,
            self.settings,
            timezone_name="Asia/Shanghai",
            budget_gate=gate,
            max_attempts=2,
        )

    def tearDown(self) -> None:
        self.db.close()
        self.temp.cleanup()

    def _plan(self, **item_overrides: object) -> dict:
        item = {
            "key": "research",
            "title": "调研城市天气",
            "objective": "阅读城市天气并给出结论",
            "worker_role": "research",
            "depends_on": [],
            "token_limit": 32_000,
        }
        item.update(item_overrides)
        return self.plans.create_plan(
            conversation_id=str(self.main["conversation_id"]),
            trace_id="trace-acceptance",
            context_pack_id=None,
            objective="调研城市天气",
            items=[item],
        )

    def _approve(self, plan: dict) -> dict:
        return self.plans.approve_plan(
            agent_id="agent-a",
            user_id=1,
            plan_id=plan["plan_id"],
            plan_version=plan["version"],
            plan_hash=plan["plan_hash"],
        )

    def _finish(
        self,
        plan: dict,
        *,
        report: dict | None = None,
        summary: str = "已核对来源",
    ) -> dict:
        task_id = str(plan["items"][0]["child_task_id"])
        with self.db.connect() as conn:
            run_id = conn.execute(
                "SELECT run_id FROM task_runs WHERE task_id = ? "
                "AND status = 'queued' ORDER BY attempt_no DESC LIMIT 1",
                (task_id,),
            ).fetchone()[0]
        self.conversation.transition_run(run_id=run_id, status="running")
        self.conversation.transition_run(run_id=run_id, status="succeeded")
        capsule = {"result": summary}
        if report is not None:
            capsule["worker_report"] = report
        self.conversation.transition_task(
            task_id=task_id,
            status="done",
            capsule=capsule,
        )
        result = self.plans.on_worker_terminal(task_id=task_id)
        assert result is not None
        return result

    def test_acceptance_requires_evidence_before_plan_is_verified(self) -> None:
        plan = self._plan(
            acceptance_criteria="结论必须附一个可核对来源",
            evidence_required=["来源链接或文件"],
        )
        approved = self._approve(plan)
        completed = self._finish(
            approved,
            report={
                "status": "done",
                "evidence_refs": ["https://example.com/weather"],
                "note": "来源已核对",
            },
        )

        item = completed["items"][0]
        self.assertEqual(item["status"], "succeeded")
        self.assertEqual(item["acceptance_status"], "submitted")
        self.assertEqual(item["evidence_refs"], ["https://example.com/weather"])
        self.assertEqual(completed["acceptance_status"], "pending")
        self.assertEqual(completed["pending_acceptance_count"], 1)

        verified = self.plans.verify_item(
            agent_id="agent-a",
            user_id=1,
            plan_id=completed["plan_id"],
            plan_item_id=item["plan_item_id"],
            decision="verified",
            note="来源可用",
        )
        self.assertEqual(verified["items"][0]["acceptance_status"], "verified")
        self.assertEqual(verified["acceptance_status"], "verified")
        self.assertEqual(verified["pending_acceptance_count"], 0)

    def test_acceptance_without_criteria_is_auto_verified(self) -> None:
        plan = self._approve(self._plan())
        completed = self._finish(plan)

        self.assertEqual(completed["items"][0]["acceptance_status"], "verified")
        self.assertEqual(completed["acceptance_status"], "verified")

    def test_plan_resolves_role_and_snapshots_role_card(self) -> None:
        self.settings.set(
            "router.butler.role_cards",
            json.dumps(
                {
                    "analysis": {
                        "agent_id": "agent-b",
                        "display_name": "分析师",
                        "scope": "只做对比",
                        "forbidden": ["不要改文件"],
                    }
                },
                ensure_ascii=False,
            ),
        )
        plan = self._plan(worker_role="analysis")
        item = plan["items"][0]

        self.assertEqual(item["worker_agent_id"], "agent-b")
        self.assertEqual(item["worker_agent_name"], "Agent B")
        self.assertEqual(item["role_card"]["display_name"], "分析师")
        self.assertEqual(item["role_card"]["scope"], "只做对比")

    def test_verify_rejects_incomplete_or_evidence_less_items(self) -> None:
        plan = self._plan(
            acceptance_criteria="必须有来源",
            evidence_required=["来源"],
        )
        approved = self._approve(plan)
        with self.assertRaises(InvalidTransitionError):
            self.plans.verify_item(
                agent_id="agent-a",
                user_id=1,
                plan_id=approved["plan_id"],
                plan_item_id=approved["items"][0]["plan_item_id"],
                decision="verified",
            )

        completed = self._finish(approved)
        with self.assertRaises(RouterPhase0Error):
            self.plans.verify_item(
                agent_id="agent-a",
                user_id=1,
                plan_id=completed["plan_id"],
                plan_item_id=completed["items"][0]["plan_item_id"],
                decision="verified",
            )

    def test_need_peer_creates_a_separate_approvable_plan(self) -> None:
        plan = self._approve(self._plan())
        completed = self._finish(
            plan,
            report={
                "status": "need_peer",
                "next_role": "analysis",
                "reason": "需要对比另一个城市",
                "title": "城市对比",
                "objective": "对比两个城市的天气差异",
                "evidence_refs": ["https://example.com/a"],
            },
        )

        item = completed["items"][0]
        self.assertEqual(item["handoff_status"], "proposed")
        self.assertEqual(item["handoff_role"], "analysis")
        self.assertEqual(item["acceptance_status"], "submitted")
        self.assertEqual(completed["acceptance_status"], "pending")
        handoff_plan = self.plans.accept_handoff(
            agent_id="agent-a",
            user_id=1,
            plan_id=completed["plan_id"],
            plan_item_id=item["plan_item_id"],
        )
        self.assertEqual(handoff_plan["status"], "awaiting_approval")
        self.assertEqual(handoff_plan["items"][0]["worker_role"], "analysis")
        self.assertEqual(handoff_plan["items"][0]["worker_agent_id"], "agent-b")
        self.assertEqual(handoff_plan["objective"], "对比两个城市的天气差异")

        source = self.plans.get_plan(
            agent_id="agent-a",
            user_id=1,
            plan_id=completed["plan_id"],
        )
        self.assertEqual(source["items"][0]["handoff_status"], "accepted")
        self.assertEqual(
            source["items"][0]["handoff_plan_id"], handoff_plan["plan_id"]
        )
        self.assertEqual(source["items"][0]["acceptance_status"], "verified")
        self.assertEqual(source["acceptance_status"], "verified")

    def test_rejecting_handoff_closes_a_step_without_criteria(self) -> None:
        plan = self._approve(self._plan())
        completed = self._finish(
            plan,
            report={
                "status": "need_peer",
                "next_role": "analysis",
                "reason": "可以继续分析",
            },
        )

        rejected = self.plans.reject_handoff(
            agent_id="agent-a",
            user_id=1,
            plan_id=completed["plan_id"],
            plan_item_id=completed["items"][0]["plan_item_id"],
        )

        self.assertEqual(rejected["items"][0]["handoff_status"], "rejected")
        self.assertEqual(rejected["items"][0]["acceptance_status"], "verified")
        self.assertEqual(rejected["acceptance_status"], "verified")


if __name__ == "__main__":
    unittest.main()

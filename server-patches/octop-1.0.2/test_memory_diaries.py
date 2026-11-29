"""Focused tests for the mobile daily diary adapter."""

from __future__ import annotations

import json
from dataclasses import dataclass
from datetime import UTC, datetime, timedelta
from octop.infra.memory.mobile_diaries import DIARY_VERSION, list_memory_diaries


TARGET_DAY = datetime.now(UTC).date() - timedelta(days=1)
PREVIOUS_DAY = TARGET_DAY - timedelta(days=1)


@dataclass
class Event:
    id: str
    session_id: str
    timestamp: datetime
    event_type: str
    content: str


class FakeMemory:
    def __init__(self) -> None:
        self.events = [
            Event(
                id="u1",
                session_id="thread-memory-diary",
                timestamp=datetime(
                    TARGET_DAY.year, TARGET_DAY.month, TARGET_DAY.day, 2, 0, tzinfo=UTC
                ),
                event_type="user_message",
                content="把记忆页的日记改成一天的工作、学习和智能体成长总结。",
            ),
            Event(
                id="a1",
                session_id="thread-memory-diary",
                timestamp=datetime(
                    TARGET_DAY.year, TARGET_DAY.month, TARGET_DAY.day, 2, 1, tzinfo=UTC
                ),
                event_type="assistant_message",
                content="已检查服务端 Episode 规则，并补上按自然日汇总完整会话的实现。",
            ),
        ]
        self.digests = {}

    def add_previous_day(self) -> None:
        self.events.extend(
            [
                Event(
                    id="u0",
                    session_id="thread-memory-diary",
                    timestamp=datetime(
                        PREVIOUS_DAY.year,
                        PREVIOUS_DAY.month,
                        PREVIOUS_DAY.day,
                        2,
                        0,
                        tzinfo=UTC,
                    ),
                    event_type="user_message",
                    content="昨天先试了按 Episode 汇总，但技术工作几乎都被过滤掉了。",
                ),
                Event(
                    id="a0",
                    session_id="thread-memory-diary",
                    timestamp=datetime(
                        PREVIOUS_DAY.year,
                        PREVIOUS_DAY.month,
                        PREVIOUS_DAY.day,
                        2,
                        1,
                        tzinfo=UTC,
                    ),
                    event_type="assistant_message",
                    content="记录了 Episode 过滤技术任务的问题，准备改成完整会话日记。",
                ),
            ]
        )

    def list_raw(self, **kwargs):
        return list(reversed(self.events))

    def list_digests(self, *, period_kind=None, limit=50):
        return sorted(self.digests.values(), key=lambda item: item.period_start, reverse=True)[:limit]

    def upsert_digest(self, digest):
        self.digests[digest.period_key] = digest


class FakeLLM:
    def call_llm(self, prompt, **_kwargs):
        assert "Technical work" in prompt
        assert "Self-Improving + Proactive Agent" in prompt
        assert "candidate lesson" in prompt
        return json.dumps(
            {
                "diaries": [
                    {
                        "date": TARGET_DAY.isoformat(),
                        "title": "把日记改成真正的每日复盘",
                        "summary": (
                            "今天的主线是把记忆页从零散 Episode 改成按自然日复盘。"
                            "\n\n你明确了内容应覆盖工作、学习和智能体成长，而不是只保留情绪片段。"
                            "\n\n我检查了生成链路，发现原规则主动排除了技术任务，"
                            "于是补上完整会话汇总，并保留了旧接口的兜底。"
                        ),
                        "growth": "我学会了先核对生成规则，再判断展示层为何显得单薄。",
                        "emotion": "reflective",
                        "source_count": 2,
                    }
                ]
            },
            ensure_ascii=False,
        )


def main() -> None:
    memory = FakeMemory()
    memory.add_previous_day()
    result = list_memory_diaries(memory, FakeLLM(), {"days": 7, "refresh": True})
    assert result["generated"] is True
    # A model that returns only one day must not silently drop the other day.
    assert len(result["items"]) == 2
    item = result["items"][0]
    assert item["period_key"] == TARGET_DAY.isoformat()
    assert item["growth"].startswith("我学会了")
    assert result["items"][1]["period_key"] == PREVIOUS_DAY.isoformat()
    assert result["items"][1]["summary"]
    assert memory.digests[TARGET_DAY.isoformat()].llm_version == DIARY_VERSION

    cached = list_memory_diaries(memory, None, {"days": 7, "refresh": False})
    assert cached["generated"] is False
    assert cached["items"][0]["title"] == "把日记改成真正的每日复盘"

    # A partial refresh must not replace an existing good diary with fallback text.
    previous = memory.digests[PREVIOUS_DAY.isoformat()]
    previous_payload = json.loads(previous.markdown)
    previous_payload["title"] = "保留这一天的成稿"
    previous.markdown = json.dumps(previous_payload, ensure_ascii=False)
    refreshed = list_memory_diaries(memory, FakeLLM(), {"days": 7, "refresh": True})
    by_day = {entry["period_key"]: entry for entry in refreshed["items"]}
    assert by_day[PREVIOUS_DAY.isoformat()]["title"] == "保留这一天的成稿"

    # A newly active day is generated on the next normal open, without pull-to-refresh.
    memory_with_gap = FakeMemory()
    first = list_memory_diaries(memory_with_gap, FakeLLM(), {"days": 7, "refresh": False})
    assert first["generated"] is True
    memory_with_gap.add_previous_day()
    filled = list_memory_diaries(memory_with_gap, FakeLLM(), {"days": 7, "refresh": False})
    assert filled["generated"] is True
    assert {entry["period_key"] for entry in filled["items"]} == {
        TARGET_DAY.isoformat(),
        PREVIOUS_DAY.isoformat(),
    }
    print("memory diary tests passed")


if __name__ == "__main__":
    main()

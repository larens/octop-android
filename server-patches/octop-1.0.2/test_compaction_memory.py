from __future__ import annotations

import threading
from types import SimpleNamespace

from langchain_core.runnables.config import var_child_runnable_config

from compaction_memory import (
    _clean_summary,
    _persist,
    _schedule_write,
    install_compaction_memory,
)


class FakeMemory:
    def __init__(self, *, existing: bool = False) -> None:
        self.existing = existing
        self.stored: list[tuple[str, str, dict]] = []
        self.replaced: list[tuple[str, str]] = []
        self.done = threading.Event()

    def find_entity_by_name(self, name: str, *, entity_type: str = "Fact"):
        return SimpleNamespace(id="entity-1", canonical_name=name) if self.existing else None

    def list_atoms(self, *, entity_id: str, include_deprecated: bool, limit: int):
        return [SimpleNamespace(id="atom-1")] if self.existing else []

    def replace_atom(self, atom_id: str, *, assertion: str, actor: str, note: str):
        self.replaced.append((atom_id, assertion))
        self.done.set()
        return SimpleNamespace(id="atom-2")

    def store(self, content: str, *, topic: str, conversation_id: str, metadata: dict):
        self.stored.append((content, topic, {"conversation_id": conversation_id, **metadata}))
        self.done.set()
        return SimpleNamespace(id="node-1")


def test_clean_summary_strips_markers():
    assert _clean_summary("<summary> hello </summary>") == "hello"
    assert _clean_summary("[rolling summary update]\n<summary>ok</summary>") == "ok"


def test_persist_creates_then_replaces_per_thread():
    fresh = FakeMemory(existing=False)
    _persist(fresh, summary="first", thread_id="thread-a", agent_id="agent-a")
    assert fresh.stored == [
        (
            "first",
            "会话摘要 · thread-a",
            {
                "conversation_id": "thread-a",
                "source": "context_compaction",
                "thread_id": "thread-a",
                "agent_id": "agent-a",
            },
        )
    ]

    existing = FakeMemory(existing=True)
    _persist(existing, summary="second", thread_id="thread-a", agent_id="agent-a")
    assert existing.replaced == [("atom-1", "second")]
    assert existing.stored == []


def test_schedule_write_uses_runnable_thread_id():
    memory = FakeMemory()
    runtime = SimpleNamespace(memory=memory)
    token = var_child_runnable_config.set({"configurable": {"thread_id": "thread-b"}})
    try:
        _schedule_write(runtime, summary="<summary>durable</summary>", agent_id="agent-b")
    finally:
        var_child_runnable_config.reset(token)

    assert memory.done.wait(2), "compaction memory writer did not run"
    assert memory.stored[0][0] == "durable"
    assert memory.stored[0][2]["thread_id"] == "thread-b"
    assert memory.stored[0][2]["agent_id"] == "agent-b"


def test_installer_wraps_summary_and_persists():
    memory = FakeMemory()
    runtime = SimpleNamespace(memory=memory)

    class FakeMiddleware:
        _lc_helper = object()

        def _create_summary(self, messages):
            return "wrapped summary"

    middleware = FakeMiddleware()
    installed = install_compaction_memory(
        middleware,
        memory_runtime=runtime,
        agent_id="agent-c",
    )
    token = var_child_runnable_config.set({"configurable": {"thread_id": "thread-c"}})
    try:
        assert installed._create_summary([]) == "wrapped summary"
    finally:
        var_child_runnable_config.reset(token)

    assert memory.done.wait(2), "wrapped summary was not persisted"
    assert memory.stored[0][0] == "wrapped summary"
    assert memory.stored[0][2]["thread_id"] == "thread-c"


if __name__ == "__main__":
    test_clean_summary_strips_markers()
    test_persist_creates_then_replaces_per_thread()
    test_schedule_write_uses_runnable_thread_id()
    test_installer_wraps_summary_and_persists()
    print("compaction memory tests passed")

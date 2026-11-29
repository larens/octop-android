"""Persist rolling compaction summaries into the agent's long-term memory.

The rolling-summary middleware already keeps the model's context bounded. This
small wrapper adds the durable part: after a summary is produced (auto or
forced), write/update one memory atom for that thread. The write runs on a
daemon thread so a slow SQLite transaction can never delay compaction.

One atom per thread is intentional. A later compaction merges the previous
summary into a newer one, so replacing the atom keeps memory current instead of
accumulating near-duplicate snapshots.
"""

from __future__ import annotations

import logging
import re
import threading
from collections.abc import Mapping
from typing import Any

from langchain_core.runnables.config import var_child_runnable_config

logger = logging.getLogger(__name__)

_WRITE_LOCK = threading.Lock()
_SUMMARY_TAG_RE = re.compile(r"</?summary>", re.I)
_ROLLING_MARKER = "[rolling summary update]"


def _thread_id_from_context() -> str | None:
    config = var_child_runnable_config.get()
    if not isinstance(config, Mapping):
        return None
    configurable = config.get("configurable")
    if isinstance(configurable, Mapping):
        value = configurable.get("thread_id")
        if isinstance(value, str) and value.strip():
            return value.strip()
    value = config.get("thread_id")
    return value.strip() if isinstance(value, str) and value.strip() else None


def _clean_summary(summary: str) -> str:
    text = _SUMMARY_TAG_RE.sub("", summary or "")
    text = text.replace(_ROLLING_MARKER, "").strip()
    return text


def _memory_topic(thread_id: str) -> str:
    return f"会话摘要 · {thread_id}"


def _persist(memory: Any, *, summary: str, thread_id: str, agent_id: str | None) -> None:
    topic = _memory_topic(thread_id)
    metadata = {
        "source": "context_compaction",
        "thread_id": thread_id,
        "agent_id": agent_id,
    }
    try:
        with _WRITE_LOCK:
            entity = memory.find_entity_by_name(topic, entity_type="Fact")
            atom = None
            if entity is not None:
                atoms = memory.list_atoms(
                    entity_id=entity.id,
                    include_deprecated=False,
                    limit=1,
                )
                atom = atoms[0] if atoms else None
            if atom is not None:
                memory.replace_atom(
                    atom.id,
                    assertion=summary,
                    actor="auto",
                    note="上下文压缩摘要",
                )
            else:
                memory.store(
                    summary,
                    topic=topic,
                    conversation_id=thread_id,
                    metadata=metadata,
                )
    except Exception:  # memory must never break compaction
        logger.warning(
            "compaction summary memory write failed agent=%s thread=%s",
            agent_id,
            thread_id,
            exc_info=True,
        )


def _schedule_write(
    runtime: Any,
    *,
    summary: str,
    agent_id: str | None,
) -> None:
    text = _clean_summary(summary)
    if not text:
        return
    thread_id = _thread_id_from_context()
    if not thread_id:
        logger.debug("compaction summary skipped: no thread_id in runnable config")
        return
    memory = getattr(runtime, "memory", None)
    if memory is None:
        return
    threading.Thread(
        target=_persist,
        kwargs={
            "memory": memory,
            "summary": text,
            "thread_id": thread_id,
            "agent_id": agent_id,
        },
        name="octop-compaction-memory",
        daemon=True,
    ).start()


def install_compaction_memory(
    middleware: Any,
    *,
    memory_runtime: Any,
    agent_id: str | None,
) -> Any:
    """Wrap one summarization middleware so successful summaries are persisted."""
    if middleware is None or memory_runtime is None:
        return middleware
    if getattr(middleware, "_octop_compaction_memory_installed", False):
        return middleware
    if not hasattr(middleware, "_lc_helper"):
        return middleware

    original_sync = getattr(middleware, "_create_summary", None)
    original_async = getattr(middleware, "_acreate_summary", None)

    if callable(original_sync):
        def _create_summary(messages: list[Any]) -> str:
            summary = original_sync(messages)
            _schedule_write(memory_runtime, summary=summary, agent_id=agent_id)
            return summary

        middleware._create_summary = _create_summary

    if callable(original_async):
        async def _acreate_summary(messages: list[Any]) -> str:
            summary = await original_async(messages)
            _schedule_write(memory_runtime, summary=summary, agent_id=agent_id)
            return summary

        middleware._acreate_summary = _acreate_summary

    middleware._octop_compaction_memory_installed = True
    return middleware


__all__ = ["install_compaction_memory"]

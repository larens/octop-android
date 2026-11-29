"""Reject non-dispatch tool calls on the Router butler.

``tools_disabled`` already hides them from the model, but a stale tool
reference or an MCP tool the catalog does not know about must not slip
through.  This middleware is the hard boundary and is only mounted on the
butler agent, never on Workers.

It also appends the dispatch contract to the system message on every model
call, so the butler gets its role even when the agent has no stored prompt
(for example before workspace bootstrap).
"""

from __future__ import annotations

import logging
from collections.abc import Awaitable, Callable
from typing import Any

from deepagents.middleware._utils import append_to_system_message
from langchain.agents.middleware import AgentMiddleware, ModelRequest, ModelResponse
from langchain_core.messages import ToolMessage
from langgraph.config import get_config
from langgraph.prebuilt.tool_node import ToolCallRequest
from langgraph.types import Command

from octop.infra.agents.butler import (
    BUTLER_PROMPT,
    BUTLER_TOOLS_ALLOWED,
    BUTLER_TOOLS_DISABLED,
)

logger = logging.getLogger(__name__)

_DENIED = (
    "`{tool}` is not available to the butler. Hand this work to an expert with "
    "`ask_agent` and report the expert's result."
)


def _config_value(request: Any, key: str) -> Any:
    try:
        config = get_config()
    except RuntimeError:
        config = None
    if isinstance(config, dict):
        configurable = config.get("configurable")
        if isinstance(configurable, dict) and configurable.get(key) is not None:
            return configurable.get(key)
    runtime = getattr(request, "runtime", None)
    for candidate in (
        getattr(runtime, "context", None),
        getattr(runtime, "config", None),
        getattr(runtime, "configurable", None),
    ):
        if isinstance(candidate, dict) and candidate.get(key) is not None:
            return candidate.get(key)
    return None


def _is_automated_turn(request: Any) -> bool:
    """Distinguish cron/worker execution from the Butler's interactive turns."""
    if _config_value(request, "octop_cron_delivery") is True:
        return True
    state = getattr(request, "state", None)
    if isinstance(state, dict) and state.get("octop_cron_delivery") is True:
        return True
    return False


def _tool_name(tool: Any) -> str:
    name = getattr(tool, "name", None)
    if isinstance(name, str) and name:
        return name
    if isinstance(tool, dict):
        return str(tool.get("name") or "")
    return ""


def _deny(tool_call: dict[str, Any]) -> ToolMessage:
    name = str(tool_call.get("name", ""))
    logger.info("butler tool blocked tool=%s", name)
    return ToolMessage(
        content=_DENIED.format(tool=name),
        tool_call_id=str(tool_call.get("id", "")),
        status="error",
    )


class ButlerToolsMiddleware(AgentMiddleware[Any, Any]):
    """Allow only dispatch, memory recall and time on the butler."""

    def wrap_model_call(
        self,
        request: ModelRequest,
        handler: Callable[[ModelRequest], ModelResponse],
    ) -> ModelResponse:
        prepared = self._prepare_model_request(request)
        return handler(prepared if prepared is not None else self._with_contract(request))

    async def awrap_model_call(
        self,
        request: ModelRequest,
        handler: Callable[[ModelRequest], Awaitable[ModelResponse]],
    ) -> ModelResponse:
        prepared = self._prepare_model_request(request)
        return await handler(prepared if prepared is not None else self._with_contract(request))

    def _prepare_model_request(self, request: ModelRequest) -> ModelRequest | None:
        if _is_automated_turn(request):
            return None
        allowed_tools = [
            tool
            for tool in request.tools
            if _tool_name(tool) not in BUTLER_TOOLS_DISABLED
        ]
        overrides: dict[str, Any] = {"tools": allowed_tools}
        if allowed_tools and _tool_name(request.tools[0]) in BUTLER_TOOLS_DISABLED:
            overrides["tool_choice"] = "auto"
        restricted = request.override(**overrides)
        return self._with_contract(restricted)

    def _with_contract(self, request: ModelRequest) -> ModelRequest:
        system = getattr(request, "system_message", None)
        if system is not None and BUTLER_PROMPT.splitlines()[0] in str(
            getattr(system, "content", "")
        ):
            return request
        return request.override(
            system_message=append_to_system_message(system, BUTLER_PROMPT)
        )

    def wrap_tool_call(
        self,
        request: ToolCallRequest,
        handler: Callable[[ToolCallRequest], ToolMessage | Command[Any]],
    ) -> ToolMessage | Command[Any]:
        if _is_automated_turn(request):
            return handler(request)
        tool_call = request.tool_call
        name = str(tool_call.get("name", ""))
        if not name or name in BUTLER_TOOLS_ALLOWED:
            return handler(request)
        return _deny(tool_call)

    async def awrap_tool_call(
        self,
        request: ToolCallRequest,
        handler: Callable[[ToolCallRequest], Awaitable[ToolMessage | Command[Any]]],
    ) -> ToolMessage | Command[Any]:
        if _is_automated_turn(request):
            return await handler(request)
        tool_call = request.tool_call
        name = str(tool_call.get("name", ""))
        if not name or name in BUTLER_TOOLS_ALLOWED:
            return await handler(request)
        return _deny(tool_call)


__all__ = ["ButlerToolsMiddleware", "_is_automated_turn"]

"""Execution event types shared between the engine and future WS/SSE broadcasters."""
from dataclasses import dataclass, field
from datetime import datetime, timezone
from typing import Any, Literal

ExecutionStatus = Literal["queued", "running", "success", "failed", "cancelled", "waiting_approval"]
NodeStatus = Literal["waiting", "running", "success", "failed", "skipped", "cancelled"]


@dataclass(slots=True)
class ExecutionEvent:
    execution_id: str
    event_type: str
    status: str
    node_id: str | None = None
    payload: dict[str, Any] = field(default_factory=dict)
    timestamp: datetime = field(default_factory=lambda: datetime.now(timezone.utc))

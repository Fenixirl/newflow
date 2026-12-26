"""Execution history and dashboard summary schemas."""
from datetime import datetime
from typing import Any

from pydantic import BaseModel


class NodeExecutionLogResponse(BaseModel):
    id: str
    node_id: str
    node_type: str
    status: str
    attempt: int
    duration_ms: int | None
    input_data: dict[str, Any] | None
    output_data: dict[str, Any] | None
    error_message: str | None
    provider_name: str | None
    model_name: str | None
    prompt_tokens: int | None
    completion_tokens: int | None
    started_at: datetime | None
    finished_at: datetime | None

    model_config = {"from_attributes": True}


class ExecutionSummaryResponse(BaseModel):
    id: str
    workflow_id: str
    workflow_name: str
    status: str
    trigger_type: str
    error_message: str | None
    total_prompt_tokens: int | None
    total_completion_tokens: int | None
    started_at: datetime
    finished_at: datetime | None


class ExecutionDetailResponse(ExecutionSummaryResponse):
    trigger_payload: dict[str, Any]
    node_logs: list[NodeExecutionLogResponse]


class DashboardSummaryResponse(BaseModel):
    total_workflows: int
    active_workflows: int
    total_executions: int
    successful_executions: int
    failed_executions: int
    connected_providers: int
    recent_executions: list[ExecutionSummaryResponse]

"""Execution history endpoints backed by persistent execution records."""
from fastapi import APIRouter, HTTPException, Query, status
from sqlalchemy import desc, select

from app.api.deps import CurrentUser, DbSession
from app.models.execution import NodeExecutionLog, WorkflowExecution
from app.models.workflow import Workflow
from app.schemas.execution import (
    ExecutionDetailResponse,
    ExecutionSummaryResponse,
    NodeExecutionLogResponse,
)

router = APIRouter(prefix="/executions", tags=["executions"])


@router.get("", response_model=list[ExecutionSummaryResponse])
def list_executions(
    current_user: CurrentUser,
    db: DbSession,
    workflow_id: str | None = None,
    limit: int = Query(default=50, ge=1, le=200),
) -> list[ExecutionSummaryResponse]:
    stmt = (
        select(WorkflowExecution, Workflow.name)
        .join(Workflow, Workflow.id == WorkflowExecution.workflow_id)
        .where(WorkflowExecution.owner_id == current_user.id)
    )
    if workflow_id:
        stmt = stmt.where(WorkflowExecution.workflow_id == workflow_id)
    rows = db.execute(stmt.order_by(desc(WorkflowExecution.started_at)).limit(limit)).all()
    return [
        ExecutionSummaryResponse(
            id=exec_row.id,
            workflow_id=exec_row.workflow_id,
            workflow_name=wf_name,
            status=exec_row.status,
            trigger_type=exec_row.trigger_type,
            error_message=exec_row.error_message,
            total_prompt_tokens=exec_row.total_prompt_tokens,
            total_completion_tokens=exec_row.total_completion_tokens,
            started_at=exec_row.started_at,
            finished_at=exec_row.finished_at,
        )
        for exec_row, wf_name in rows
    ]


@router.get("/{execution_id}", response_model=ExecutionDetailResponse)
def get_execution(execution_id: str, current_user: CurrentUser, db: DbSession) -> ExecutionDetailResponse:
    row = db.execute(
        select(WorkflowExecution, Workflow.name)
        .join(Workflow, Workflow.id == WorkflowExecution.workflow_id)
        .where(WorkflowExecution.id == execution_id, WorkflowExecution.owner_id == current_user.id)
    ).first()
    if row is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Execution not found.")
    exec_row, wf_name = row
    logs = db.scalars(
        select(NodeExecutionLog)
        .where(NodeExecutionLog.execution_id == exec_row.id)
        .order_by(NodeExecutionLog.created_at)
    ).all()
    return ExecutionDetailResponse(
        id=exec_row.id,
        workflow_id=exec_row.workflow_id,
        workflow_name=wf_name,
        status=exec_row.status,
        trigger_type=exec_row.trigger_type,
        trigger_payload=exec_row.trigger_payload or {},
        error_message=exec_row.error_message,
        total_prompt_tokens=exec_row.total_prompt_tokens,
        total_completion_tokens=exec_row.total_completion_tokens,
        started_at=exec_row.started_at,
        finished_at=exec_row.finished_at,
        node_logs=[NodeExecutionLogResponse.model_validate(log) for log in logs],
    )

"""Dashboard aggregate metrics endpoint computed from persistent database rows."""
from fastapi import APIRouter
from sqlalchemy import desc, func, select

from app.api.deps import CurrentUser, DbSession
from app.models.ai_provider import AIProvider
from app.models.execution import WorkflowExecution
from app.models.workflow import Workflow
from app.schemas.execution import DashboardSummaryResponse, ExecutionSummaryResponse

router = APIRouter(prefix="/dashboard", tags=["dashboard"])


@router.get("/summary", response_model=DashboardSummaryResponse)
def get_dashboard_summary(current_user: CurrentUser, db: DbSession) -> DashboardSummaryResponse:
    total_workflows = db.scalar(
        select(func.count(Workflow.id)).where(Workflow.owner_id == current_user.id)
    ) or 0
    active_workflows = db.scalar(
        select(func.count(Workflow.id)).where(
            Workflow.owner_id == current_user.id, Workflow.is_active.is_(True)
        )
    ) or 0
    total_executions = db.scalar(
        select(func.count(WorkflowExecution.id)).where(WorkflowExecution.owner_id == current_user.id)
    ) or 0
    successful_executions = db.scalar(
        select(func.count(WorkflowExecution.id)).where(
            WorkflowExecution.owner_id == current_user.id,
            WorkflowExecution.status == "success",
        )
    ) or 0
    failed_executions = db.scalar(
        select(func.count(WorkflowExecution.id)).where(
            WorkflowExecution.owner_id == current_user.id,
            WorkflowExecution.status == "failed",
        )
    ) or 0
    connected_providers = db.scalar(
        select(func.count(AIProvider.id)).where(
            AIProvider.owner_id == current_user.id,
            AIProvider.last_status == "connected",
        )
    ) or 0

    rows = db.execute(
        select(WorkflowExecution, Workflow.name)
        .join(Workflow, Workflow.id == WorkflowExecution.workflow_id)
        .where(WorkflowExecution.owner_id == current_user.id)
        .order_by(desc(WorkflowExecution.started_at))
        .limit(10)
    ).all()

    recent = [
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

    return DashboardSummaryResponse(
        total_workflows=total_workflows,
        active_workflows=active_workflows,
        total_executions=total_executions,
        successful_executions=successful_executions,
        failed_executions=failed_executions,
        connected_providers=connected_providers,
        recent_executions=recent,
    )

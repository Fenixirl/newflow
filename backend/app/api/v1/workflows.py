"""Workflow CRUD, validation, duplicate, export, and validated import endpoints."""
from copy import deepcopy
from fastapi import APIRouter, HTTPException, status
from sqlalchemy import desc, select

from app.api.deps import CurrentUser, DbSession
from app.engine.validator import validate_workflow_document
from app.models.workflow import Workflow
from app.schemas.workflow import (
    ValidationResult,
    WorkflowCreate,
    WorkflowDocumentV1,
    WorkflowResponse,
    WorkflowSummaryResponse,
    WorkflowUpdate,
)

router = APIRouter(prefix="/workflows", tags=["workflows"])


def _get_owned_workflow(workflow_id: str, owner_id: str, db: DbSession) -> Workflow:
    wf = db.scalar(select(Workflow).where(Workflow.id == workflow_id, Workflow.owner_id == owner_id))
    if wf is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Workflow not found.")
    return wf


def _to_response(wf: Workflow) -> WorkflowResponse:
    defn = wf.definition or {}
    return WorkflowResponse(
        id=wf.id,
        owner_id=wf.owner_id,
        name=wf.name,
        description=wf.description,
        schema_version=wf.schema_version,
        is_active=wf.is_active,
        tags=wf.tags or [],
        version=wf.version,
        node_count=len(defn.get("nodes", [])),
        edge_count=len(defn.get("edges", [])),
        definition=defn,
        created_at=wf.created_at,
        updated_at=wf.updated_at,
    )


def _to_summary(wf: Workflow) -> WorkflowSummaryResponse:
    defn = wf.definition or {}
    return WorkflowSummaryResponse(
        id=wf.id,
        name=wf.name,
        description=wf.description,
        schema_version=wf.schema_version,
        is_active=wf.is_active,
        tags=wf.tags or [],
        version=wf.version,
        node_count=len(defn.get("nodes", [])),
        edge_count=len(defn.get("edges", [])),
        updated_at=wf.updated_at,
    )


@router.get("", response_model=list[WorkflowSummaryResponse])
def list_workflows(current_user: CurrentUser, db: DbSession) -> list[WorkflowSummaryResponse]:
    rows = db.scalars(
        select(Workflow)
        .where(Workflow.owner_id == current_user.id)
        .order_by(desc(Workflow.updated_at))
    ).all()
    return [_to_summary(wf) for wf in rows]


@router.post("", response_model=WorkflowResponse, status_code=status.HTTP_201_CREATED)
def create_workflow(payload: WorkflowCreate, current_user: CurrentUser, db: DbSession) -> WorkflowResponse:
    validation = validate_workflow_document(payload.definition)
    if not validation.valid:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
            detail={"message": "Workflow validation failed.", "issues": [i.model_dump() for i in validation.issues]},
        )
    definition_dict = payload.definition.model_dump()
    wf = Workflow(
        owner_id=current_user.id,
        name=payload.name.strip(),
        description=payload.description.strip(),
        schema_version=payload.definition.schema_version,
        is_active=payload.is_active,
        tags=payload.tags,
        definition=definition_dict,
    )
    db.add(wf)
    db.commit()
    db.refresh(wf)
    return _to_response(wf)


@router.get("/{workflow_id}", response_model=WorkflowResponse)
def get_workflow(workflow_id: str, current_user: CurrentUser, db: DbSession) -> WorkflowResponse:
    return _to_response(_get_owned_workflow(workflow_id, current_user.id, db))


@router.put("/{workflow_id}", response_model=WorkflowResponse)
def update_workflow(
    workflow_id: str,
    payload: WorkflowUpdate,
    current_user: CurrentUser,
    db: DbSession,
) -> WorkflowResponse:
    wf = _get_owned_workflow(workflow_id, current_user.id, db)
    if payload.name is not None:
        wf.name = payload.name.strip()
    if payload.description is not None:
        wf.description = payload.description.strip()
    if payload.is_active is not None:
        wf.is_active = payload.is_active
    if payload.tags is not None:
        wf.tags = payload.tags
    if payload.definition is not None:
        validation = validate_workflow_document(payload.definition)
        if not validation.valid:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
                detail={"message": "Workflow validation failed.", "issues": [i.model_dump() for i in validation.issues]},
            )
        wf.definition = payload.definition.model_dump()
        wf.schema_version = payload.definition.schema_version
        wf.version += 1

    db.commit()
    db.refresh(wf)
    return _to_response(wf)


@router.delete("/{workflow_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_workflow(workflow_id: str, current_user: CurrentUser, db: DbSession) -> None:
    wf = _get_owned_workflow(workflow_id, current_user.id, db)
    db.delete(wf)
    db.commit()


@router.post("/{workflow_id}/duplicate", response_model=WorkflowResponse, status_code=status.HTTP_201_CREATED)
def duplicate_workflow(workflow_id: str, current_user: CurrentUser, db: DbSession) -> WorkflowResponse:
    source = _get_owned_workflow(workflow_id, current_user.id, db)
    copied_def = deepcopy(source.definition or {})
    copied_name = f"{source.name} (Copy)"[:160]
    copied_def["name"] = copied_name
    clone = Workflow(
        owner_id=current_user.id,
        name=copied_name,
        description=source.description,
        schema_version=source.schema_version,
        is_active=False,
        tags=list(source.tags or []),
        definition=copied_def,
    )
    db.add(clone)
    db.commit()
    db.refresh(clone)
    return _to_response(clone)


@router.post("/validate", response_model=ValidationResult)
def validate_workflow(document: WorkflowDocumentV1, current_user: CurrentUser) -> ValidationResult:
    _ = current_user
    return validate_workflow_document(document)


@router.get("/{workflow_id}/export", response_model=WorkflowDocumentV1)
def export_workflow(workflow_id: str, current_user: CurrentUser, db: DbSession) -> WorkflowDocumentV1:
    wf = _get_owned_workflow(workflow_id, current_user.id, db)
    return WorkflowDocumentV1.model_validate(wf.definition)


@router.post("/import", response_model=WorkflowResponse, status_code=status.HTTP_201_CREATED)
def import_workflow(document: WorkflowDocumentV1, current_user: CurrentUser, db: DbSession) -> WorkflowResponse:
    validation = validate_workflow_document(document)
    if not validation.valid:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
            detail={"message": "Imported workflow failed validation.", "issues": [i.model_dump() for i in validation.issues]},
        )
    wf = Workflow(
        owner_id=current_user.id,
        name=document.name.strip(),
        description=document.description.strip(),
        schema_version=document.schema_version,
        is_active=False,  # Imported workflows stay disabled until reviewed by the user.
        tags=["imported"],
        definition=document.model_dump(),
    )
    db.add(wf)
    db.commit()
    db.refresh(wf)
    return _to_response(wf)

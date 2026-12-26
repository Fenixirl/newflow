"""Versioned workflow document (v1.0) and workflow CRUD schemas."""
from datetime import datetime
from typing import Any, Literal

from pydantic import BaseModel, Field

SUPPORTED_SCHEMA_VERSIONS = ("1.0",)

NodeCategory = Literal[
    "triggers",
    "ai",
    "logic",
    "data",
    "api",
    "code",
    "database",
    "communication",
]


class NodePosition(BaseModel):
    x: float = 0.0
    y: float = 0.0


class NodeDef(BaseModel):
    id: str = Field(min_length=1, max_length=120)
    type: str = Field(min_length=1, max_length=120)
    category: NodeCategory
    label: str = Field(min_length=1, max_length=160)
    position: NodePosition = Field(default_factory=NodePosition)
    config: dict[str, Any] = Field(default_factory=dict)
    disabled: bool = False


class EdgeDef(BaseModel):
    id: str = Field(min_length=1, max_length=120)
    source_node_id: str = Field(min_length=1, max_length=120)
    source_port: str = Field(default="main", min_length=1, max_length=64)
    target_node_id: str = Field(min_length=1, max_length=120)
    target_port: str = Field(default="main", min_length=1, max_length=64)
    condition: str | None = None


class WorkflowSettings(BaseModel):
    timeout_seconds: int = Field(default=300, ge=5, le=3600)
    max_retries: int = Field(default=2, ge=0, le=10)
    error_policy: Literal["stop", "continue", "error_handler"] = "stop"
    timezone: str = "UTC"


class WorkflowDocumentV1(BaseModel):
    schema_version: str = "1.0"
    name: str = Field(min_length=1, max_length=160)
    description: str = Field(default="", max_length=4000)
    nodes: list[NodeDef] = Field(default_factory=list)
    edges: list[EdgeDef] = Field(default_factory=list)
    settings: WorkflowSettings = Field(default_factory=WorkflowSettings)


class ValidationIssue(BaseModel):
    severity: Literal["error", "warning"]
    code: str
    message: str
    node_id: str | None = None
    edge_id: str | None = None


class ValidationResult(BaseModel):
    valid: bool
    schema_version: str
    node_count: int
    edge_count: int
    execution_order: list[str] = Field(default_factory=list)
    issues: list[ValidationIssue] = Field(default_factory=list)


class WorkflowCreate(BaseModel):
    name: str = Field(min_length=1, max_length=160)
    description: str = Field(default="", max_length=4000)
    is_active: bool = False
    tags: list[str] = Field(default_factory=list)
    definition: WorkflowDocumentV1


class WorkflowUpdate(BaseModel):
    name: str | None = Field(default=None, min_length=1, max_length=160)
    description: str | None = Field(default=None, max_length=4000)
    is_active: bool | None = None
    tags: list[str] | None = None
    definition: WorkflowDocumentV1 | None = None


class WorkflowResponse(BaseModel):
    id: str
    owner_id: str
    name: str
    description: str
    schema_version: str
    is_active: bool
    tags: list[str]
    version: int
    node_count: int
    edge_count: int
    definition: dict[str, Any]
    created_at: datetime
    updated_at: datetime


class WorkflowSummaryResponse(BaseModel):
    id: str
    name: str
    description: str
    schema_version: str
    is_active: bool
    tags: list[str]
    version: int
    node_count: int
    edge_count: int
    updated_at: datetime

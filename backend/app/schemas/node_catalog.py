"""Node catalog definition schema."""
from typing import Literal

from pydantic import BaseModel

from app.schemas.workflow import NodeCategory


class NodeCatalogItem(BaseModel):
    type: str
    name: str
    category: NodeCategory
    description: str
    inputs: list[str]
    outputs: list[str]
    implementation_status: Literal["validated", "planned"]
    target_phase: int

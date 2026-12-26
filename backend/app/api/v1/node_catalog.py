"""Node catalog endpoint exposing Categories A–H metadata."""
from fastapi import APIRouter

from app.api.deps import CurrentUser
from app.schemas.node_catalog import NodeCatalogItem
from app.schemas.workflow import NodeCategory
from app.services.node_registry import list_nodes

router = APIRouter(prefix="/nodes", tags=["nodes"])


@router.get("", response_model=list[NodeCatalogItem])
def get_node_catalog(
    current_user: CurrentUser,
    category: NodeCategory | None = None,
    q: str | None = None,
) -> list[NodeCatalogItem]:
    _ = current_user
    return list_nodes(category=category, query=q)

"""Aggregate API v1 routers."""
from fastapi import APIRouter

from app.api.v1 import ai_providers, auth, credentials, dashboard, executions, node_catalog, workflows

api_v1_router = APIRouter(prefix="/api/v1")
api_v1_router.include_router(auth.router)
api_v1_router.include_router(dashboard.router)
api_v1_router.include_router(workflows.router)
api_v1_router.include_router(executions.router)
api_v1_router.include_router(node_catalog.router)
api_v1_router.include_router(ai_providers.router)
api_v1_router.include_router(credentials.router)

"""Health endpoint reporting real backend, database, and Redis connectivity."""
from fastapi import APIRouter
import redis.asyncio as aioredis
from sqlalchemy import text

from app.api.deps import DbSession
from app.core.config import get_settings

router = APIRouter(tags=["health"])


@router.get("/health")
async def health_check(db: DbSession) -> dict:
    settings = get_settings()
    db_status = "ok"
    try:
        db.execute(text("SELECT 1"))
    except Exception:
        db_status = "error"

    redis_status = "unavailable"
    if settings.redis_url:
        client = aioredis.from_url(settings.redis_url, socket_connect_timeout=1, socket_timeout=1)
        try:
            if await client.ping():
                redis_status = "ok"
        except Exception:
            redis_status = "unreachable"
        finally:
            await client.aclose()

    overall = "ok" if db_status == "ok" else "degraded"
    return {
        "status": overall,
        "service": settings.app_name,
        "version": settings.app_version,
        "environment": settings.app_env,
        "database": db_status,
        "redis": redis_status,
    }

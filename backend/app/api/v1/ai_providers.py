"""AI Provider management, connection testing, and dynamic model discovery endpoints."""
from fastapi import APIRouter, HTTPException, Query, status
import httpx
from sqlalchemy import desc, select, update

from app.api.deps import CurrentUser, DbSession
from app.core.security import decrypt_secret, encrypt_secret, mask_secret
from app.db.base import utc_now
from app.models.ai_provider import AIProvider
from app.schemas.ai_provider import (
    AIProviderCreate,
    AIProviderResponse,
    AIProviderUpdate,
    ProviderModelsResponse,
    ProviderTestResponse,
)
from app.services.ai_providers import build_provider_client
from app.services.ai_providers.openai_compat import normalize_openai_base_url

router = APIRouter(prefix="/ai/providers", tags=["ai-providers"])


def _get_owned_provider(provider_id: str, owner_id: str, db: DbSession) -> AIProvider:
    provider = db.scalar(
        select(AIProvider).where(AIProvider.id == provider_id, AIProvider.owner_id == owner_id)
    )
    if provider is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="AI provider not found.")
    return provider


def _to_response(provider: AIProvider) -> AIProviderResponse:
    return AIProviderResponse(
        id=provider.id,
        name=provider.name,
        provider_kind=provider.provider_kind,
        base_url=provider.base_url,
        api_key_configured=bool(provider.encrypted_api_key),
        api_key_preview=provider.api_key_preview,
        default_model=provider.default_model,
        fallback_enabled=provider.fallback_enabled,
        timeout_seconds=provider.timeout_seconds,
        max_retries=provider.max_retries,
        is_primary=provider.is_primary,
        last_status=provider.last_status,
        last_error=provider.last_error,
        last_checked_at=provider.last_checked_at,
        created_at=provider.created_at,
        updated_at=provider.updated_at,
    )


@router.get("", response_model=list[AIProviderResponse])
def list_providers(current_user: CurrentUser, db: DbSession) -> list[AIProviderResponse]:
    rows = db.scalars(
        select(AIProvider)
        .where(AIProvider.owner_id == current_user.id)
        .order_by(desc(AIProvider.is_primary), desc(AIProvider.updated_at))
    ).all()
    return [_to_response(p) for p in rows]


@router.post("", response_model=AIProviderResponse, status_code=status.HTTP_201_CREATED)
def create_provider(payload: AIProviderCreate, current_user: CurrentUser, db: DbSession) -> AIProviderResponse:
    if payload.is_primary:
        db.execute(
            update(AIProvider)
            .where(AIProvider.owner_id == current_user.id)
            .values(is_primary=False)
        )
    encrypted_key = encrypt_secret(payload.api_key.strip()) if payload.api_key and payload.api_key.strip() else None
    preview = mask_secret(payload.api_key) if encrypted_key else "not set"
    provider = AIProvider(
        owner_id=current_user.id,
        name=payload.name.strip(),
        provider_kind=payload.provider_kind,
        base_url=normalize_openai_base_url(payload.base_url),
        encrypted_api_key=encrypted_key,
        api_key_preview=preview,
        default_model=payload.default_model.strip() if payload.default_model else None,
        fallback_enabled=payload.fallback_enabled,
        timeout_seconds=payload.timeout_seconds,
        max_retries=payload.max_retries,
        is_primary=payload.is_primary,
    )
    db.add(provider)
    db.commit()
    db.refresh(provider)
    return _to_response(provider)


@router.put("/{provider_id}", response_model=AIProviderResponse)
def update_provider(
    provider_id: str,
    payload: AIProviderUpdate,
    current_user: CurrentUser,
    db: DbSession,
) -> AIProviderResponse:
    provider = _get_owned_provider(provider_id, current_user.id, db)
    if payload.is_primary:
        db.execute(
            update(AIProvider)
            .where(AIProvider.owner_id == current_user.id, AIProvider.id != provider.id)
            .values(is_primary=False)
        )
    if payload.name is not None:
        provider.name = payload.name.strip()
    if payload.base_url is not None:
        provider.base_url = normalize_openai_base_url(payload.base_url)
    if payload.api_key is not None:
        cleaned_key = payload.api_key.strip()
        provider.encrypted_api_key = encrypt_secret(cleaned_key) if cleaned_key else None
        provider.api_key_preview = mask_secret(cleaned_key) if cleaned_key else "not set"
    if payload.default_model is not None:
        provider.default_model = payload.default_model.strip() or None
    if payload.fallback_enabled is not None:
        provider.fallback_enabled = payload.fallback_enabled
    if payload.timeout_seconds is not None:
        provider.timeout_seconds = payload.timeout_seconds
    if payload.max_retries is not None:
        provider.max_retries = payload.max_retries
    if payload.is_primary is not None:
        provider.is_primary = payload.is_primary

    db.commit()
    db.refresh(provider)
    return _to_response(provider)


@router.delete("/{provider_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_provider(provider_id: str, current_user: CurrentUser, db: DbSession) -> None:
    provider = _get_owned_provider(provider_id, current_user.id, db)
    db.delete(provider)
    db.commit()


@router.post("/{provider_id}/test", response_model=ProviderTestResponse)
async def test_provider(provider_id: str, current_user: CurrentUser, db: DbSession) -> ProviderTestResponse:
    provider = _get_owned_provider(provider_id, current_user.id, db)
    api_key = decrypt_secret(provider.encrypted_api_key) if provider.encrypted_api_key else None
    client = build_provider_client(
        base_url=provider.base_url,
        api_key=api_key,
        provider_kind=provider.provider_kind,
        timeout_seconds=provider.timeout_seconds,
    )
    probe = await client.test_connection()
    now = utc_now()
    provider.last_status = "connected" if probe.connected else "error"
    provider.last_error = probe.error
    provider.last_checked_at = now
    db.commit()

    return ProviderTestResponse(
        provider_id=provider.id,
        status="connected" if probe.connected else "error",
        latency_ms=probe.latency_ms,
        model_count=probe.model_count,
        error=probe.error,
        checked_at=now,
    )


@router.get("/{provider_id}/models", response_model=ProviderModelsResponse)
async def discover_provider_models(
    provider_id: str,
    current_user: CurrentUser,
    db: DbSession,
    ready_only: bool = False,
    supports_tools: bool | None = None,
    supports_vision: bool | None = None,
    min_context: int | None = Query(default=None, ge=1),
) -> ProviderModelsResponse:
    provider = _get_owned_provider(provider_id, current_user.id, db)
    api_key = decrypt_secret(provider.encrypted_api_key) if provider.encrypted_api_key else None
    client = build_provider_client(
        base_url=provider.base_url,
        api_key=api_key,
        provider_kind=provider.provider_kind,
        timeout_seconds=provider.timeout_seconds,
    )
    try:
        models = await client.list_models(
            ready_only=ready_only,
            supports_tools=supports_tools,
            supports_vision=supports_vision,
            min_context=min_context,
        )
    except httpx.HTTPStatusError as exc:
        raise HTTPException(
            status_code=status.HTTP_502_BAD_GATEWAY,
            detail=f"Provider returned HTTP {exc.response.status_code} while listing models.",
        )
    except httpx.RequestError as exc:
        raise HTTPException(
            status_code=status.HTTP_502_BAD_GATEWAY,
            detail=f"Could not reach AI provider endpoint ({exc.__class__.__name__}).",
        )
    except ValueError:
        raise HTTPException(
            status_code=status.HTTP_502_BAD_GATEWAY,
            detail="AI provider returned invalid JSON for /models.",
        )

    return ProviderModelsResponse(
        provider_id=provider.id,
        provider_name=provider.name,
        models=models,
        source_url=f"{normalize_openai_base_url(provider.base_url)}/models",
    )

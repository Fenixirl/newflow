"""AI provider factory helpers."""
from app.services.ai_providers.base import BaseAIProviderClient
from app.services.ai_providers.openai_compat import OpenAICompatibleClient


def build_provider_client(
    *,
    base_url: str,
    api_key: str | None,
    provider_kind: str,
    timeout_seconds: int,
) -> BaseAIProviderClient:
    return OpenAICompatibleClient(
        base_url=base_url,
        api_key=api_key,
        provider_kind=provider_kind,
        timeout_seconds=timeout_seconds,
    )

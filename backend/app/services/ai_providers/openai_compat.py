"""OpenAI-compatible client supporting FreeLLMAPI and generic gateways."""
import time
from typing import Any

import httpx

from app.schemas.ai_provider import DiscoveredModel
from app.services.ai_providers.base import BaseAIProviderClient, ProviderProbeResult


def normalize_openai_base_url(base_url: str) -> str:
    """Ensure base URL ends cleanly with /v1 without producing /v1/v1."""
    cleaned = base_url.strip().rstrip("/")
    if cleaned.endswith("/v1"):
        return cleaned
    return f"{cleaned}/v1"


def _parse_model_row(row: dict[str, Any], default_provider: str | None) -> DiscoveredModel | None:
    model_id = row.get("id")
    if not isinstance(model_id, str) or not model_id.strip():
        return None
    name = row.get("name") if isinstance(row.get("name"), str) else model_id
    provider = row.get("owned_by") or row.get("provider") or default_provider
    if not isinstance(provider, str):
        provider = default_provider

    caps = row.get("capabilities") if isinstance(row.get("capabilities"), dict) else {}

    def _opt_bool(*keys: str) -> bool | None:
        for k in keys:
            val = row.get(k)
            if isinstance(val, bool):
                return val
            val = caps.get(k)
            if isinstance(val, bool):
                return val
        return None

    context_window = row.get("context_window") or row.get("context_length")
    if not isinstance(context_window, int):
        context_window = None

    available: bool | None = None
    if isinstance(row.get("available"), bool):
        available = row["available"]
    elif isinstance(row.get("execution_status"), str):
        available = row["execution_status"].lower() == "ready"

    return DiscoveredModel(
        id=model_id.strip(),
        name=name.strip(),
        provider=provider,
        context_window=context_window,
        supports_tools=_opt_bool("supports_tools", "tools", "tool_calling"),
        supports_vision=_opt_bool("supports_vision", "vision"),
        supports_streaming=_opt_bool("supports_streaming", "streaming"),
        supports_structured_output=_opt_bool("supports_structured_output", "structured_output", "json_schema"),
        available=available,
    )


class OpenAICompatibleClient(BaseAIProviderClient):
    """HTTP client for FreeLLMAPI, OpenRouter, OpenAI, Groq, Cerebras, Mistral, and local servers."""

    def __init__(
        self,
        *,
        base_url: str,
        api_key: str | None,
        provider_kind: str = "freellmapi",
        timeout_seconds: int = 60,
        transport: httpx.AsyncBaseTransport | None = None,
    ) -> None:
        self.base_url = normalize_openai_base_url(base_url)
        self.api_key = api_key
        self.provider_kind = provider_kind
        self.timeout_seconds = timeout_seconds
        self._transport = transport

    def _headers(self) -> dict[str, str]:
        headers = {"Accept": "application/json"}
        if self.api_key:
            headers["Authorization"] = f"Bearer {self.api_key}"
        return headers

    async def list_models(
        self,
        *,
        ready_only: bool = False,
        supports_tools: bool | None = None,
        supports_vision: bool | None = None,
        min_context: int | None = None,
    ) -> list[DiscoveredModel]:
        params: dict[str, str] = {}
        # FreeLLMAPI supports server-side capability & readiness filters on GET /v1/models.
        if self.provider_kind == "freellmapi":
            if ready_only:
                params["execution_status"] = "ready"
            if supports_tools is not None:
                params["supports_tools"] = str(supports_tools).lower()
            if supports_vision is not None:
                params["supports_vision"] = str(supports_vision).lower()
            if min_context is not None:
                params["min_context"] = str(min_context)

        async with httpx.AsyncClient(
            timeout=httpx.Timeout(self.timeout_seconds),
            transport=self._transport,
        ) as client:
            response = await client.get(
                f"{self.base_url}/models",
                headers=self._headers(),
                params=params or None,
            )
            response.raise_for_status()
            body = response.json()

        raw_rows = body.get("data", []) if isinstance(body, dict) else []
        models: list[DiscoveredModel] = []
        for row in raw_rows:
            if isinstance(row, dict):
                parsed = _parse_model_row(row, default_provider=self.provider_kind)
                if parsed is not None:
                    models.append(parsed)
        return models

    async def test_connection(self) -> ProviderProbeResult:
        started = time.perf_counter()
        try:
            models = await self.list_models(ready_only=False)
            latency_ms = int((time.perf_counter() - started) * 1000)
            return ProviderProbeResult(
                connected=True,
                latency_ms=latency_ms,
                model_count=len(models),
            )
        except httpx.HTTPStatusError as exc:
            latency_ms = int((time.perf_counter() - started) * 1000)
            status = exc.response.status_code
            if status in (401, 403):
                message = f"Authentication failed (HTTP {status}). Verify the provider API key."
            elif status == 429:
                message = "Provider rate-limited the connection check (HTTP 429)."
            else:
                message = f"Provider returned HTTP {status}."
            return ProviderProbeResult(
                connected=False,
                latency_ms=latency_ms,
                model_count=None,
                error=message,
            )
        except httpx.RequestError as exc:
            return ProviderProbeResult(
                connected=False,
                latency_ms=None,
                model_count=None,
                error=f"Unable to reach provider endpoint: {exc.__class__.__name__}.",
            )
        except ValueError:
            return ProviderProbeResult(
                connected=False,
                latency_ms=None,
                model_count=None,
                error="Provider endpoint did not return valid JSON.",
            )

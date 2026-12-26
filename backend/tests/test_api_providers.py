"""Tests for AI provider CRUD, key masking, and FreeLLMAPI client (test-only mock HTTP transport)."""
from fastapi.testclient import TestClient
import httpx
import pytest

from app.services.ai_providers.openai_compat import OpenAICompatibleClient, normalize_openai_base_url


def test_normalize_openai_base_url():
    assert normalize_openai_base_url("https://llm.example.com") == "https://llm.example.com/v1"
    assert normalize_openai_base_url("https://llm.example.com/") == "https://llm.example.com/v1"
    assert normalize_openai_base_url("https://llm.example.com/v1") == "https://llm.example.com/v1"
    assert normalize_openai_base_url("https://llm.example.com/v1/") == "https://llm.example.com/v1"


@pytest.mark.asyncio
async def test_freellmapi_model_discovery_and_capabilities():
    captured_requests: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        captured_requests.append(request)
        return httpx.Response(
            200,
            json={
                "data": [
                    {
                        "id": "auto",
                        "name": "Auto Router",
                        "provider": "freellmapi",
                        "execution_status": "ready",
                        "capabilities": {"supports_tools": True, "supports_vision": False, "streaming": True},
                        "context_window": 128000,
                    },
                    {
                        "id": "vision-model-x",
                        "owned_by": "openrouter",
                        "supports_vision": True,
                        "context_length": 64000,
                    },
                ]
            },
        )

    client = OpenAICompatibleClient(
        base_url="https://remote-gateway.example.com",
        api_key="freellmapi-test-key",
        provider_kind="freellmapi",
        transport=httpx.MockTransport(handler),
    )
    models = await client.list_models(ready_only=True, supports_tools=True, min_context=32000)
    assert len(models) == 2
    assert models[0].id == "auto"
    assert models[0].supports_tools is True
    assert models[0].supports_vision is False
    assert models[0].available is True
    assert models[1].supports_vision is True
    assert models[1].supports_tools is None  # Unreported capability stays None, never assumed True.

    req = captured_requests[0]
    assert req.url.path == "/v1/models"
    assert req.headers["Authorization"] == "Bearer freellmapi-test-key"
    assert req.url.params["execution_status"] == "ready"
    assert req.url.params["supports_tools"] == "true"
    assert req.url.params["min_context"] == "32000"


@pytest.mark.asyncio
async def test_provider_probe_handles_auth_and_rate_limit():
    for status_code, expected_fragment in ((401, "Authentication failed"), (429, "rate-limited")):
        client = OpenAICompatibleClient(
            base_url="https://remote.example.com/v1",
            api_key="bad-key",
            provider_kind="freellmapi",
            transport=httpx.MockTransport(lambda _r, code=status_code: httpx.Response(code)),
        )
        probe = await client.test_connection()
        assert probe.connected is False
        assert probe.error is not None and expected_fragment in probe.error


def test_provider_api_crud_masks_api_key(client: TestClient, auth_headers: dict[str, str]):
    create = client.post(
        "/api/v1/ai/providers",
        headers=auth_headers,
        json={
            "name": "My Remote FreeLLMAPI",
            "provider_kind": "freellmapi",
            "base_url": "https://freellmapi.example.org",
            "api_key": "freellmapi-verysecretkey42",
            "default_model": "auto",
            "is_primary": True,
        },
    )
    assert create.status_code == 201, create.text
    body = create.json()
    assert "verysecretkey42" not in str(body)
    assert body["api_key_configured"] is True
    assert body["api_key_preview"] == "****ey42"
    assert body["base_url"] == "https://freellmapi.example.org/v1"
    assert body["is_primary"] is True

    provider_id = body["id"]
    listed = client.get("/api/v1/ai/providers", headers=auth_headers)
    assert listed.status_code == 200
    assert "verysecretkey42" not in listed.text
    assert client.delete(f"/api/v1/ai/providers/{provider_id}", headers=auth_headers).status_code == 204

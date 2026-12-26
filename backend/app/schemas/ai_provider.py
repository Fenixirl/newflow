"""AI provider and model discovery schemas (secrets are write-only)."""
from datetime import datetime
from typing import Literal

from pydantic import BaseModel, Field, field_validator

ProviderKind = Literal[
    "freellmapi",
    "openrouter",
    "openai",
    "gemini_compatible",
    "groq",
    "cerebras",
    "mistral",
    "custom_openai",
    "local_openai",
]


class AIProviderCreate(BaseModel):
    name: str = Field(min_length=1, max_length=120)
    provider_kind: ProviderKind = "freellmapi"
    base_url: str = Field(min_length=8, max_length=512)
    api_key: str | None = Field(default=None, max_length=512)
    default_model: str | None = Field(default=None, max_length=160)
    fallback_enabled: bool = True
    timeout_seconds: int = Field(default=60, ge=5, le=300)
    max_retries: int = Field(default=2, ge=0, le=10)
    is_primary: bool = False

    @field_validator("base_url")
    @classmethod
    def validate_url(cls, v: str) -> str:
        cleaned = v.strip().rstrip("/")
        if not (cleaned.startswith("http://") or cleaned.startswith("https://")):
            raise ValueError("base_url must start with http:// or https://")
        return cleaned


class AIProviderUpdate(BaseModel):
    name: str | None = Field(default=None, min_length=1, max_length=120)
    base_url: str | None = Field(default=None, min_length=8, max_length=512)
    api_key: str | None = Field(default=None, max_length=512)
    default_model: str | None = Field(default=None, max_length=160)
    fallback_enabled: bool | None = None
    timeout_seconds: int | None = Field(default=None, ge=5, le=300)
    max_retries: int | None = Field(default=None, ge=0, le=10)
    is_primary: bool | None = None

    @field_validator("base_url")
    @classmethod
    def validate_url(cls, v: str | None) -> str | None:
        if v is None:
            return None
        cleaned = v.strip().rstrip("/")
        if not (cleaned.startswith("http://") or cleaned.startswith("https://")):
            raise ValueError("base_url must start with http:// or https://")
        return cleaned


class AIProviderResponse(BaseModel):
    id: str
    name: str
    provider_kind: str
    base_url: str
    api_key_configured: bool
    api_key_preview: str
    default_model: str | None
    fallback_enabled: bool
    timeout_seconds: int
    max_retries: int
    is_primary: bool
    last_status: str
    last_error: str | None
    last_checked_at: datetime | None
    created_at: datetime
    updated_at: datetime


class DiscoveredModel(BaseModel):
    id: str
    name: str
    provider: str | None = None
    context_window: int | None = None
    supports_tools: bool | None = None
    supports_vision: bool | None = None
    supports_streaming: bool | None = None
    supports_structured_output: bool | None = None
    available: bool | None = None


class ProviderTestResponse(BaseModel):
    provider_id: str
    status: Literal["connected", "error"]
    latency_ms: int | None = None
    model_count: int | None = None
    error: str | None = None
    checked_at: datetime


class ProviderModelsResponse(BaseModel):
    provider_id: str
    provider_name: str
    models: list[DiscoveredModel]
    source_url: str

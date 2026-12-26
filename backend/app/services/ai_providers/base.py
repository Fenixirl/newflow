"""Abstract AI provider interface decoupling the workflow engine from any single gateway."""
from abc import ABC, abstractmethod
from dataclasses import dataclass

from app.schemas.ai_provider import DiscoveredModel


@dataclass(slots=True)
class ProviderProbeResult:
    connected: bool
    latency_ms: int | None
    model_count: int | None
    error: str | None = None


class BaseAIProviderClient(ABC):
    """Contract implemented by FreeLLMAPI and any OpenAI-compatible AI gateway."""

    @abstractmethod
    async def list_models(
        self,
        *,
        ready_only: bool = False,
        supports_tools: bool | None = None,
        supports_vision: bool | None = None,
        min_context: int | None = None,
    ) -> list[DiscoveredModel]:
        """Dynamically discover available models from the provider."""

    @abstractmethod
    async def test_connection(self) -> ProviderProbeResult:
        """Probe provider reachability and authentication."""

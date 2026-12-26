"""Environment-driven application settings."""
from functools import lru_cache
import logging
import secrets
from typing import Literal

from cryptography.fernet import Fernet
from pydantic import Field, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict

logger = logging.getLogger(__name__)

_PLACEHOLDER_PREFIXES = ("CHANGE_ME", "REPLACE_ME")


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore",
    )

    app_name: str = "AI Workflow Studio API"
    app_version: str = "0.1.0"
    app_env: Literal["development", "staging", "production", "test"] = "development"
    app_debug: bool = False
    log_level: str = "INFO"

    jwt_secret_key: str = ""
    jwt_algorithm: str = "HS256"
    jwt_expire_minutes: int = Field(default=1440, ge=5, le=43200)

    encryption_key: str = ""

    database_url: str = "sqlite:///./dev_newflow.db"
    redis_url: str = "redis://localhost:6379/0"

    cors_allowed_origins: str = "http://localhost:3000,http://127.0.0.1:3000"

    default_execution_timeout_seconds: int = Field(default=300, ge=5, le=3600)
    default_http_timeout_seconds: int = Field(default=30, ge=1, le=300)
    default_max_retries: int = Field(default=3, ge=0, le=10)

    freellmapi_base_url: str = ""
    freellmapi_api_key: str = ""

    @field_validator("database_url")
    @classmethod
    def validate_db_url(cls, v: str) -> str:
        if not v.strip():
            raise ValueError("DATABASE_URL must not be empty")
        return v.strip()

    @property
    def cors_origins_list(self) -> list[str]:
        return [o.strip() for o in self.cors_allowed_origins.split(",") if o.strip()]

    def resolve_jwt_secret(self) -> str:
        secret = self.jwt_secret_key.strip()
        if not secret or secret.startswith(_PLACEHOLDER_PREFIXES):
            if self.app_env == "production":
                raise RuntimeError("JWT_SECRET_KEY must be set to a strong random value in production.")
            generated = secrets.token_urlsafe(48)
            logger.warning("JWT_SECRET_KEY not configured; using ephemeral key for %s session.", self.app_env)
            object.__setattr__(self, "jwt_secret_key", generated)
            return generated
        return secret

    def resolve_encryption_key(self) -> bytes:
        key = self.encryption_key.strip()
        if not key or key.startswith(_PLACEHOLDER_PREFIXES):
            if self.app_env == "production":
                raise RuntimeError("ENCRYPTION_KEY must be set to a valid Fernet key in production.")
            generated = Fernet.generate_key().decode("ascii")
            logger.warning("ENCRYPTION_KEY not configured; using ephemeral key for %s session.", self.app_env)
            object.__setattr__(self, "encryption_key", generated)
            return generated.encode("ascii")
        # Validate format early so misconfiguration fails immediately.
        key_bytes = key.encode("ascii")
        Fernet(key_bytes)
        return key_bytes


@lru_cache
def get_settings() -> Settings:
    return Settings()

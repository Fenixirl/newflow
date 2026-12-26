"""Write-only encrypted credential schemas."""
from datetime import datetime
from typing import Any

from pydantic import BaseModel, Field


class CredentialCreate(BaseModel):
    name: str = Field(min_length=1, max_length=120)
    credential_type: str = Field(min_length=1, max_length=64)
    payload: dict[str, Any] = Field(min_length=1)


class CredentialResponse(BaseModel):
    id: str
    name: str
    credential_type: str
    masked_preview: str
    created_at: datetime
    updated_at: datetime

    model_config = {"from_attributes": True}

"""Write-only encrypted credential vault endpoints."""
import json

from fastapi import APIRouter, HTTPException, status
from sqlalchemy import desc, select

from app.api.deps import CurrentUser, DbSession
from app.core.security import encrypt_secret, mask_secret
from app.models.credential import Credential
from app.schemas.credential import CredentialCreate, CredentialResponse

router = APIRouter(prefix="/credentials", tags=["credentials"])


def _preview_from_payload(payload: dict) -> str:
    for candidate in ("api_key", "token", "secret", "password", "bot_token"):
        val = payload.get(candidate)
        if isinstance(val, str) and val.strip():
            return mask_secret(val)
    return f"{len(payload)} field(s) stored"


@router.get("", response_model=list[CredentialResponse])
def list_credentials(current_user: CurrentUser, db: DbSession) -> list[CredentialResponse]:
    rows = db.scalars(
        select(Credential)
        .where(Credential.owner_id == current_user.id)
        .order_by(desc(Credential.updated_at))
    ).all()
    return [CredentialResponse.model_validate(c) for c in rows]


@router.post("", response_model=CredentialResponse, status_code=status.HTTP_201_CREATED)
def create_credential(payload: CredentialCreate, current_user: CurrentUser, db: DbSession) -> CredentialResponse:
    serialized = json.dumps(payload.payload)
    cred = Credential(
        owner_id=current_user.id,
        name=payload.name.strip(),
        credential_type=payload.credential_type.strip().lower(),
        encrypted_payload=encrypt_secret(serialized),
        masked_preview=_preview_from_payload(payload.payload),
    )
    db.add(cred)
    db.commit()
    db.refresh(cred)
    return CredentialResponse.model_validate(cred)


@router.delete("/{credential_id}", status_code=status.HTTP_204_NO_CONTENT)
def delete_credential(credential_id: str, current_user: CurrentUser, db: DbSession) -> None:
    cred = db.scalar(
        select(Credential).where(Credential.id == credential_id, Credential.owner_id == current_user.id)
    )
    if cred is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Credential not found.")
    db.delete(cred)
    db.commit()

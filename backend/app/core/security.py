"""Cryptographic helpers: encryption-at-rest, password hashing, JWT, secret masking."""
from datetime import datetime, timedelta, timezone
import hashlib
import hmac
import secrets
from typing import Any

from cryptography.fernet import Fernet, InvalidToken
import jwt

from app.core.config import get_settings

_PBKDF2_ITERATIONS = 310_000
_SENSITIVE_KEY_FRAGMENTS = (
    "api_key",
    "apikey",
    "password",
    "passwd",
    "secret",
    "token",
    "authorization",
    "private_key",
    "connection_string",
    "dsn",
)


def hash_password(password: str) -> str:
    """Hash a password using PBKDF2-HMAC-SHA256 with a random 16-byte salt."""
    if len(password) < 8:
        raise ValueError("Password must be at least 8 characters long.")
    salt = secrets.token_bytes(16)
    digest = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, _PBKDF2_ITERATIONS)
    return f"pbkdf2_sha256${_PBKDF2_ITERATIONS}${salt.hex()}${digest.hex()}"


def verify_password(password: str, stored_hash: str) -> bool:
    """Constant-time verification for stored PBKDF2-HMAC-SHA256 hashes."""
    try:
        scheme, iter_str, salt_hex, hash_hex = stored_hash.split("$", 3)
        if scheme != "pbkdf2_sha256":
            return False
        iterations = int(iter_str)
        salt = bytes.fromhex(salt_hex)
        expected = bytes.fromhex(hash_hex)
    except (ValueError, TypeError):
        return False
    actual = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iterations)
    return hmac.compare_digest(actual, expected)


def create_access_token(subject: str, email: str) -> tuple[str, int]:
    """Mint a signed HS256 JWT access token and return (token, expires_in_seconds)."""
    settings = get_settings()
    secret = settings.resolve_jwt_secret()
    expires_delta = timedelta(minutes=settings.jwt_expire_minutes)
    now = datetime.now(timezone.utc)
    payload = {
        "sub": subject,
        "email": email,
        "iat": int(now.timestamp()),
        "exp": int((now + expires_delta).timestamp()),
        "type": "access",
    }
    token = jwt.encode(payload, secret, algorithm=settings.jwt_algorithm)
    return token, int(expires_delta.total_seconds())


def decode_access_token(token: str) -> dict[str, Any]:
    """Verify and decode a signed HS256 JWT access token."""
    settings = get_settings()
    secret = settings.resolve_jwt_secret()
    payload = jwt.decode(token, secret, algorithms=[settings.jwt_algorithm])
    if payload.get("type") != "access" or not payload.get("sub"):
        raise jwt.InvalidTokenError("Invalid token type or missing subject")
    return payload


def _fernet() -> Fernet:
    return Fernet(get_settings().resolve_encryption_key())


def encrypt_secret(plaintext: str) -> str:
    """Encrypt a credential string for persistent storage."""
    return _fernet().encrypt(plaintext.encode("utf-8")).decode("ascii")


def decrypt_secret(ciphertext: str) -> str:
    """Decrypt a stored credential string; raises ValueError on tampering or wrong key."""
    try:
        return _fernet().decrypt(ciphertext.encode("ascii")).decode("utf-8")
    except InvalidToken as exc:
        raise ValueError("Unable to decrypt stored secret; check ENCRYPTION_KEY.") from exc


def mask_secret(value: str | None) -> str:
    """Return a non-reversible masked preview safe for API responses and UI."""
    if not value:
        return "not set"
    cleaned = value.strip()
    if len(cleaned) <= 4:
        return "****"
    return f"****{cleaned[-4:]}"


def redact_sensitive_data(value: Any) -> Any:
    """Recursively redact values under sensitive keys before logging or persisting execution IO."""
    if isinstance(value, dict):
        sanitized: dict[str, Any] = {}
        for k, v in value.items():
            key_lower = str(k).lower()
            if any(frag in key_lower for frag in _SENSITIVE_KEY_FRAGMENTS):
                sanitized[k] = "[REDACTED]"
            else:
                sanitized[k] = redact_sensitive_data(v)
        return sanitized
    if isinstance(value, list):
        return [redact_sensitive_data(item) for item in value]
    if isinstance(value, str) and value.startswith(("freellmapi-", "sk-", "Bearer ")):
        if value.startswith("Bearer "):
            return "Bearer [REDACTED]"
        return f"[REDACTED:{mask_secret(value)}]"
    return value

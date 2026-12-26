"""Unit tests for encryption, password hashing, JWT, secret masking, and log redaction."""
import logging

import pytest

from app.core.logging import SecretRedactionFilter
from app.core.security import (
    create_access_token,
    decode_access_token,
    decrypt_secret,
    encrypt_secret,
    hash_password,
    mask_secret,
    redact_sensitive_data,
    verify_password,
)


def test_password_hash_and_verify():
    pw = "SuperSecure!Pass99"
    stored = hash_password(pw)
    assert stored != pw
    assert stored.startswith("pbkdf2_sha256$")
    assert verify_password(pw, stored) is True
    assert verify_password("wrong-password", stored) is False


def test_password_rejects_short():
    with pytest.raises(ValueError):
        hash_password("short")


def test_encrypt_decrypt_roundtrip():
    secret = "freellmapi-demo-key-987654321"
    encrypted = encrypt_secret(secret)
    assert secret not in encrypted
    assert decrypt_secret(encrypted) == secret


def test_mask_secret():
    assert mask_secret(None) == "not set"
    assert mask_secret("") == "not set"
    assert mask_secret("1234") == "****"
    assert mask_secret("freellmapi-abc123XYZ9") == "****XYZ9"


def test_jwt_roundtrip():
    token, ttl = create_access_token("user-1", "test@example.com")
    assert ttl > 0
    payload = decode_access_token(token)
    assert payload["sub"] == "user-1"
    assert payload["email"] == "test@example.com"


def test_redact_sensitive_data():
    sample = {
        "api_key": "freellmapi-super-secret",
        "nested": {"Authorization": "Bearer abc.def.ghi", "safe": "hello"},
        "items": ["freellmapi-leaked", {"password": "pw"}],
    }
    redacted = redact_sensitive_data(sample)
    assert redacted["api_key"] == "[REDACTED]"
    assert redacted["nested"]["Authorization"] == "[REDACTED]"
    assert redacted["nested"]["safe"] == "hello"
    assert "freellmapi-leaked" not in redacted["items"][0]
    assert redacted["items"][1]["password"] == "[REDACTED]"


def test_log_redaction_filter():
    flt = SecretRedactionFilter()
    record = logging.LogRecord(
        name="test",
        level=logging.INFO,
        pathname=__file__,
        lineno=1,
        msg="Calling upstream with Authorization: Bearer topsecretvalue and key freellmapi-xyz123",
        args=(),
        exc_info=None,
    )
    assert flt.filter(record) is True
    assert "topsecretvalue" not in record.getMessage()
    assert "freellmapi-xyz123" not in record.getMessage()

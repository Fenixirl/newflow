"""API tests for health, authentication, and protected endpoints."""
from fastapi.testclient import TestClient


def test_health_endpoint(client: TestClient):
    resp = client.get("/health")
    assert resp.status_code == 200
    body = resp.json()
    assert body["status"] == "ok"
    assert body["database"] == "ok"
    assert body["redis"] == "unavailable"


def test_protected_endpoint_requires_auth(client: TestClient):
    assert client.get("/api/v1/workflows").status_code == 401
    assert client.get("/api/v1/dashboard/summary").status_code == 401
    assert client.get("/api/v1/auth/me").status_code == 401


def test_register_duplicate_and_login(client: TestClient):
    payload = {
        "email": "user@example.com",
        "display_name": "Demo User",
        "password": "ValidPassword!123",
    }
    first = client.post("/api/v1/auth/register", json=payload)
    assert first.status_code == 201
    dup = client.post("/api/v1/auth/register", json=payload)
    assert dup.status_code == 409

    bad_login = client.post("/api/v1/auth/login", json={"email": "user@example.com", "password": "wrong"})
    assert bad_login.status_code == 401

    ok_login = client.post(
        "/api/v1/auth/login",
        json={"email": "user@example.com", "password": "ValidPassword!123"},
    )
    assert ok_login.status_code == 200
    token = ok_login.json()["access_token"]
    me = client.get("/api/v1/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert me.status_code == 200
    assert me.json()["email"] == "user@example.com"

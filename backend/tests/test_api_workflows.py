"""API tests for workflow CRUD, validation, import/export, dashboard summary, and node catalog."""
from fastapi.testclient import TestClient


def _sample_doc(name: str = "My Flow") -> dict:
    return {
        "schema_version": "1.0",
        "name": name,
        "description": "Sample automation",
        "nodes": [
            {"id": "t1", "type": "trigger.manual", "category": "triggers", "label": "Manual"},
            {"id": "d1", "type": "data.json_parser", "category": "data", "label": "Parse"},
        ],
        "edges": [
            {"id": "e1", "source_node_id": "t1", "target_node_id": "d1"},
        ],
        "settings": {"timeout_seconds": 120, "max_retries": 2, "error_policy": "stop", "timezone": "UTC"},
    }


def test_workflow_crud_duplicate_export_import(client: TestClient, auth_headers: dict[str, str]):
    create = client.post(
        "/api/v1/workflows",
        headers=auth_headers,
        json={
            "name": "Initial Flow",
            "description": "First test workflow",
            "is_active": True,
            "tags": ["phase1"],
            "definition": _sample_doc("Initial Flow"),
        },
    )
    assert create.status_code == 201, create.text
    wf_id = create.json()["id"]
    assert create.json()["node_count"] == 2
    assert create.json()["edge_count"] == 1

    # Dashboard reflects real DB row.
    dash = client.get("/api/v1/dashboard/summary", headers=auth_headers)
    assert dash.status_code == 200
    assert dash.json()["total_workflows"] == 1
    assert dash.json()["active_workflows"] == 1
    assert dash.json()["total_executions"] == 0

    # Duplicate creates inactive copy.
    dup = client.post(f"/api/v1/workflows/{wf_id}/duplicate", headers=auth_headers)
    assert dup.status_code == 201
    assert dup.json()["is_active"] is False
    assert dup.json()["name"].endswith("(Copy)")

    # Export and re-import.
    exported = client.get(f"/api/v1/workflows/{wf_id}/export", headers=auth_headers)
    assert exported.status_code == 200
    imported = client.post("/api/v1/workflows/import", headers=auth_headers, json=exported.json())
    assert imported.status_code == 201
    assert imported.json()["is_active"] is False

    # Reject cyclic workflow import.
    cyclic = _sample_doc("Bad Cycle")
    cyclic["edges"].append({"id": "e2", "source_node_id": "d1", "target_node_id": "t1"})
    bad = client.post("/api/v1/workflows/import", headers=auth_headers, json=cyclic)
    assert bad.status_code == 422

    # Update & delete.
    upd = client.put(f"/api/v1/workflows/{wf_id}", headers=auth_headers, json={"is_active": False})
    assert upd.status_code == 200
    assert upd.json()["is_active"] is False
    assert client.delete(f"/api/v1/workflows/{wf_id}", headers=auth_headers).status_code == 204
    assert client.get(f"/api/v1/workflows/{wf_id}", headers=auth_headers).status_code == 404


def test_node_catalog_categories_and_search(client: TestClient, auth_headers: dict[str, str]):
    all_nodes = client.get("/api/v1/nodes", headers=auth_headers)
    assert all_nodes.status_code == 200
    categories = {item["category"] for item in all_nodes.json()}
    assert categories == {"triggers", "ai", "logic", "data", "api", "code", "database", "communication"}

    ai_nodes = client.get("/api/v1/nodes?category=ai&q=research", headers=auth_headers)
    assert ai_nodes.status_code == 200
    assert any(item["type"] == "ai.research_agent" for item in ai_nodes.json())


def test_credentials_are_write_only_and_masked(client: TestClient, auth_headers: dict[str, str]):
    create = client.post(
        "/api/v1/credentials",
        headers=auth_headers,
        json={"name": "Telegram Bot", "credential_type": "telegram", "payload": {"bot_token": "123456:SECRETTOKEN99"}},
    )
    assert create.status_code == 201
    body = create.json()
    assert "SECRETTOKEN99" not in str(body)
    assert body["masked_preview"] == "****EN99"

    listed = client.get("/api/v1/credentials", headers=auth_headers)
    assert listed.status_code == 200
    assert "SECRETTOKEN99" not in listed.text

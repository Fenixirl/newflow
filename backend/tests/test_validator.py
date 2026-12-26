"""Unit tests for decoupled workflow DAG validation and expression checking."""
from app.engine.validator import validate_workflow_document
from app.schemas.workflow import EdgeDef, NodeDef, WorkflowDocumentV1


def test_valid_linear_workflow():
    doc = WorkflowDocumentV1(
        name="Linear",
        nodes=[
            NodeDef(id="t1", type="trigger.manual", category="triggers", label="Start"),
            NodeDef(
                id="n2",
                type="data.text_formatter",
                category="data",
                label="Format",
                config={"template": "Hello {{nodes.t1.output.name}}"},
            ),
        ],
        edges=[EdgeDef(id="e1", source_node_id="t1", target_node_id="n2")],
    )
    result = validate_workflow_document(doc)
    assert result.valid is True
    assert result.execution_order == ["t1", "n2"]
    assert result.issues == []


def test_cycle_detected():
    doc = WorkflowDocumentV1(
        name="Cycle",
        nodes=[
            NodeDef(id="a", type="data.mapper", category="data", label="A"),
            NodeDef(id="b", type="data.mapper", category="data", label="B"),
        ],
        edges=[
            EdgeDef(id="e1", source_node_id="a", target_node_id="b"),
            EdgeDef(id="e2", source_node_id="b", target_node_id="a"),
        ],
    )
    result = validate_workflow_document(doc)
    assert result.valid is False
    assert any(i.code == "graph.cycle_detected" for i in result.issues)


def test_missing_node_in_edge_and_expression():
    doc = WorkflowDocumentV1(
        name="Broken Refs",
        nodes=[
            NodeDef(
                id="a",
                type="data.mapper",
                category="data",
                label="A",
                config={"input": "{{nodes.ghost.output}}"},
            ),
        ],
        edges=[EdgeDef(id="e1", source_node_id="a", target_node_id="missing")],
    )
    result = validate_workflow_document(doc)
    assert result.valid is False
    codes = {i.code for i in result.issues}
    assert "edge.missing_target" in codes
    assert "expression.missing_node" in codes


def test_self_loop_rejected():
    doc = WorkflowDocumentV1(
        name="Self Loop",
        nodes=[NodeDef(id="a", type="logic.if", category="logic", label="IF")],
        edges=[EdgeDef(id="e1", source_node_id="a", target_node_id="a")],
    )
    result = validate_workflow_document(doc)
    assert result.valid is False
    assert any(i.code == "edge.self_loop" for i in result.issues)

"""Structural and DAG validation for versioned workflow documents."""
from collections import deque
import re

from app.schemas.workflow import (
    SUPPORTED_SCHEMA_VERSIONS,
    ValidationIssue,
    ValidationResult,
    WorkflowDocumentV1,
)

EXPRESSION_PATTERN = re.compile(r"\{\{\s*([a-zA-Z0-9_.\-]+)\s*\}\}")
_VALID_EXPRESSION_ROOTS = ("nodes.", "trigger.", "env.", "loop.")


def _validate_expressions(value: object, node_id: str, node_ids: set[str], issues: list[ValidationIssue]) -> None:
    """Flag malformed or unresolved node references inside string config values."""
    if isinstance(value, str):
        for match in EXPRESSION_PATTERN.finditer(value):
            expr = match.group(1)
            if not expr.startswith(_VALID_EXPRESSION_ROOTS):
                issues.append(
                    ValidationIssue(
                        severity="warning",
                        code="expression.unknown_root",
                        message=f"Expression '{{{{{expr}}}}}' uses an unrecognized root namespace.",
                        node_id=node_id,
                    )
                )
            elif expr.startswith("nodes."):
                parts = expr.split(".")
                if len(parts) < 2 or parts[1] not in node_ids:
                    ref_id = parts[1] if len(parts) >= 2 else ""
                    issues.append(
                        ValidationIssue(
                            severity="error",
                            code="expression.missing_node",
                            message=f"Expression '{{{{{expr}}}}}' references unknown node '{ref_id}'.",
                            node_id=node_id,
                        )
                    )
    elif isinstance(value, dict):
        for child in value.values():
            _validate_expressions(child, node_id, node_ids, issues)
    elif isinstance(value, list):
        for item in value:
            _validate_expressions(item, node_id, node_ids, issues)


def validate_workflow_document(document: WorkflowDocumentV1) -> ValidationResult:
    """Validate schema version, ID uniqueness, edge references, expressions, and DAG acyclicity."""
    issues: list[ValidationIssue] = []

    if document.schema_version not in SUPPORTED_SCHEMA_VERSIONS:
        issues.append(
            ValidationIssue(
                severity="error",
                code="schema.unsupported_version",
                message=f"Unsupported schema_version '{document.schema_version}'. Supported: {', '.join(SUPPORTED_SCHEMA_VERSIONS)}.",
            )
        )

    node_ids: set[str] = set()
    trigger_count = 0
    for node in document.nodes:
        if node.id in node_ids:
            issues.append(
                ValidationIssue(
                    severity="error",
                    code="node.duplicate_id",
                    message=f"Duplicate node id '{node.id}'.",
                    node_id=node.id,
                )
            )
        node_ids.add(node.id)
        if node.category == "triggers":
            trigger_count += 1

    if not document.nodes:
        issues.append(
            ValidationIssue(
                severity="warning",
                code="workflow.empty",
                message="Workflow has no nodes yet.",
            )
        )
    elif trigger_count == 0:
        issues.append(
            ValidationIssue(
                severity="warning",
                code="workflow.no_trigger",
                message="Workflow has no trigger node; add a Trigger node before scheduling or running it.",
            )
        )

    edge_ids: set[str] = set()
    adjacency: dict[str, list[str]] = {nid: [] for nid in node_ids}
    in_degree: dict[str, int] = {nid: 0 for nid in node_ids}

    for edge in document.edges:
        if edge.id in edge_ids:
            issues.append(
                ValidationIssue(
                    severity="error",
                    code="edge.duplicate_id",
                    message=f"Duplicate edge id '{edge.id}'.",
                    edge_id=edge.id,
                )
            )
        edge_ids.add(edge.id)

        if edge.source_node_id not in node_ids:
            issues.append(
                ValidationIssue(
                    severity="error",
                    code="edge.missing_source",
                    message=f"Edge '{edge.id}' references missing source node '{edge.source_node_id}'.",
                    edge_id=edge.id,
                )
            )
            continue
        if edge.target_node_id not in node_ids:
            issues.append(
                ValidationIssue(
                    severity="error",
                    code="edge.missing_target",
                    message=f"Edge '{edge.id}' references missing target node '{edge.target_node_id}'.",
                    edge_id=edge.id,
                )
            )
            continue
        if edge.source_node_id == edge.target_node_id:
            issues.append(
                ValidationIssue(
                    severity="error",
                    code="edge.self_loop",
                    message=f"Edge '{edge.id}' creates a self-loop on node '{edge.source_node_id}'.",
                    node_id=edge.source_node_id,
                    edge_id=edge.id,
                )
            )
            continue

        adjacency[edge.source_node_id].append(edge.target_node_id)
        in_degree[edge.target_node_id] += 1

    # Validate {{nodes.*}} and {{trigger.*}} expressions inside node configs.
    for node in document.nodes:
        _validate_expressions(node.config, node.id, node_ids, issues)

    # Kahn's topological sort for deterministic execution ordering and cycle detection.
    queue = deque(sorted(nid for nid, deg in in_degree.items() if deg == 0))
    order: list[str] = []
    while queue:
        current = queue.popleft()
        order.append(current)
        for neighbor in adjacency[current]:
            in_degree[neighbor] -= 1
            if in_degree[neighbor] == 0:
                queue.append(neighbor)

    if len(order) < len(node_ids):
        cyclic_nodes = sorted(nid for nid, deg in in_degree.items() if deg > 0)
        issues.append(
            ValidationIssue(
                severity="error",
                code="graph.cycle_detected",
                message=f"Circular dependency detected involving nodes: {', '.join(cyclic_nodes)}.",
            )
        )
        order = []

    has_errors = any(issue.severity == "error" for issue in issues)
    return ValidationResult(
        valid=not has_errors,
        schema_version=document.schema_version,
        node_count=len(document.nodes),
        edge_count=len(document.edges),
        execution_order=order,
        issues=issues,
    )

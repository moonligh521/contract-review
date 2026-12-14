# -*- coding: utf-8 -*-
"""Validate contract-review-openapi.yaml against data-dictionary numeric contract."""
from __future__ import annotations

import re
import sys
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parent
SPEC = ROOT / "contract-review-openapi.yaml"

# MIME / platform enums that may remain string (not domain business enums from dict §2)
ALLOWED_STRING_ENUM_CONTEXTS = {
    "mediaType",  # MIME types
}


def collect_refs(node, acc: set[str]) -> None:
    if isinstance(node, dict):
        for k, v in node.items():
            if k == "$ref" and isinstance(v, str) and v.startswith("#/"):
                acc.add(v)
            else:
                collect_refs(v, acc)
    elif isinstance(node, list):
        for item in node:
            collect_refs(item, acc)


def resolve_pointer(doc: dict, ref: str):
    assert ref.startswith("#/")
    cur = doc
    for part in ref[2:].split("/"):
        part = part.replace("~1", "/").replace("~0", "~")
        if not isinstance(cur, dict) or part not in cur:
            return None
        cur = cur[part]
    return cur


def find_string_enums(node, path: str = "", hits: list | None = None) -> list:
    if hits is None:
        hits = []
    if isinstance(node, dict):
        t = node.get("type")
        if t == "string" and "enum" in node:
            # skip if parent path ends with allowed property
            prop = path.rsplit(".", 1)[-1] if path else ""
            if prop not in ALLOWED_STRING_ENUM_CONTEXTS:
                hits.append((path or "<root>", node.get("enum")))
        if t == "string" and "const" in node and isinstance(node.get("const"), str):
            # business const as string?
            if prop_name_looks_business(path):
                hits.append((path + ".const", node.get("const")))
        for k, v in node.items():
            find_string_enums(v, f"{path}.{k}" if path else k, hits)
    elif isinstance(node, list):
        for i, item in enumerate(node):
            find_string_enums(item, f"{path}[{i}]", hits)
    return hits


def prop_name_looks_business(path: str) -> bool:
    leaf = path.rsplit(".", 1)[-1]
    return leaf in {
        "type",
        "action",
        "anchorType",
        "status",
        "decision",
        "outcome",
        "findingKind",
        "revisionStatus",
    }


def walk_properties_missing_desc(node, schema_name: str, hits: list) -> None:
    if not isinstance(node, dict):
        return
    props = node.get("properties")
    if isinstance(props, dict):
        for pname, pschema in props.items():
            if not isinstance(pschema, dict):
                continue
            # $ref-only without description is not OK per requirement
            has_desc = "description" in pschema
            if not has_desc and "$ref" in pschema and len(pschema) == 1:
                hits.append(f"{schema_name}.{pname}")
            elif not has_desc and "allOf" not in pschema and "$ref" not in pschema and "oneOf" not in pschema and "anyOf" not in pschema:
                # primitive inline without description
                if pschema.get("type") is not None or "enum" in pschema or "const" in pschema:
                    hits.append(f"{schema_name}.{pname}")
            elif not has_desc and "allOf" in pschema:
                hits.append(f"{schema_name}.{pname}")
            # recurse nested object properties
            walk_properties_missing_desc(pschema, f"{schema_name}.{pname}", hits)
    for key in ("allOf", "oneOf", "anyOf"):
        for i, sub in enumerate(node.get(key) or []):
            if isinstance(sub, dict) and sub.get("type") == "object":
                walk_properties_missing_desc(sub, f"{schema_name}/{key}[{i}]", hits)
            elif isinstance(sub, dict) and "properties" in sub:
                walk_properties_missing_desc(sub, f"{schema_name}/{key}[{i}]", hits)


def main() -> int:
    text = SPEC.read_text(encoding="utf-8")
    doc = yaml.safe_load(text)

    paths = doc.get("paths") or {}
    path_count = len(paths)
    op_count = 0
    for path_item in paths.values():
        if not isinstance(path_item, dict):
            continue
        for method in ("get", "post", "put", "patch", "delete", "head", "options", "trace"):
            if method in path_item:
                op_count += 1

    # ResourceId check
    resource_id = ((doc.get("components") or {}).get("schemas") or {}).get("ResourceId") or {}
    rid_ok = (
        resource_id.get("type") == "integer"
        and resource_id.get("format") == "int64"
        and resource_id.get("minimum") == 1
        and "uuid" not in str(resource_id).lower()
    )

    uuid_format_hits = re.findall(r"format:\s*uuid", text)
    uuid_example_hits = re.findall(
        r"[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}",
        text,
    )

    # string business enums
    string_enums = find_string_enums(doc.get("components", {}).get("schemas", {}))

    # playbookId leftover as string business code
    playbook_id_as_code = []
    if re.search(r"name:\s*playbookId\b", text):
        playbook_id_as_code.append("query param playbookId still present")
    # CreateReviewRequest etc.
    schemas = (doc.get("components") or {}).get("schemas") or {}
    for sname in ("CreateReviewRequest", "PlaybookVersionRequest", "PublishPlaybookRequest", "PlaybookValidation", "CreatePlaybookRequest"):
        s = schemas.get(sname) or {}
        props = s.get("properties") or {}
        if "playbookId" in props:
            playbook_id_as_code.append(f"{sname}.playbookId")
        if sname == "CreatePlaybookRequest" and "id" in props and "playbookCode" not in props:
            playbook_id_as_code.append("CreatePlaybookRequest missing playbookCode")
    playbook = schemas.get("Playbook") or {}
    pprops = playbook.get("properties") or {}
    playbook_shape_ok = "id" in pprops and "playbookCode" in pprops

    # refs
    refs: set[str] = set()
    collect_refs(doc, refs)
    unresolved = []
    for ref in sorted(refs):
        if resolve_pointer(doc, ref) is None:
            unresolved.append(ref)

    # object additionalProperties / unevaluatedProperties
    missing_ap = []
    for sname, schema in schemas.items():
        if not isinstance(schema, dict):
            continue
        if schema.get("type") == "object" and "properties" in schema:
            if "additionalProperties" not in schema and "unevaluatedProperties" not in schema:
                missing_ap.append(sname)
        if "allOf" in schema and schema.get("unevaluatedProperties") is not False and "additionalProperties" not in schema:
            # composition schemas should use unevaluatedProperties: false
            if sname not in ("Finding", "Revision", "RevisionTarget", "InsertRevisionTarget", "ExportDetail") and "oneOf" not in schema:
                if "allOf" in schema and "unevaluatedProperties" not in schema:
                    missing_ap.append(f"{sname}(allOf)")

    missing_desc: list[str] = []
    for sname, schema in schemas.items():
        if isinstance(schema, dict):
            walk_properties_missing_desc(schema, sname, missing_desc)

    # path params must not exist
    path_params = re.findall(r"\{[^}]+\}", "\n".join(paths.keys()))

    print("=== OpenAPI validation report ===")
    print(f"file: {SPEC}")
    print(f"paths: {path_count}")
    print(f"operations: {op_count}")
    print(f"ResourceId int64 min1: {'OK' if rid_ok else 'FAIL'} -> {resource_id}")
    print(f"format:uuid count: {len(uuid_format_hits)}")
    print(f"UUID-looking examples/strings: {len(uuid_example_hits)}")
    print(f"string business enums/const: {len(string_enums)}")
    for p, e in string_enums[:30]:
        print(f"  - {p}: {e}")
    print(f"playbookCode rename leftovers: {playbook_id_as_code or 'none'}")
    print(f"Playbook has id+playbookCode: {'OK' if playbook_shape_ok else 'FAIL'}")
    print(f"refs total: {len(refs)}; unresolved: {len(unresolved)}")
    for r in unresolved[:20]:
        print(f"  - {r}")
    print(f"path template params: {path_params or 'none'}")
    print(f"schemas missing additionalProperties/unevaluatedProperties: {len(missing_ap)}")
    for n in missing_ap[:20]:
        print(f"  - {n}")
    print(f"properties missing Chinese description (heuristic): {len(missing_desc)}")
    for n in missing_desc[:30]:
        print(f"  - {n}")

    ok = (
        rid_ok
        and len(uuid_format_hits) == 0
        and len(uuid_example_hits) == 0
        and len(string_enums) == 0
        and not playbook_id_as_code
        and playbook_shape_ok
        and not unresolved
        and not path_params
        and path_count > 0
        and op_count > 0
    )
    print(f"OVERALL: {'PASS' if ok else 'FAIL'}")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())

#!/usr/bin/env python3
"""Static validation for the five ChristmasPets Blockbench source models."""
from __future__ import annotations

import json
import sys
import zipfile
from pathlib import Path

EXPECTED = {"rudolph", "snowman", "penguin", "santa", "nutcracker"}
REQUIRED_ANIMATIONS = {"idle", "walk", "special"}


def walk_outliner(nodes, elements: set[str], groups: set[str]) -> None:
    for node in nodes:
        if isinstance(node, str):
            elements.add(node)
        elif isinstance(node, dict):
            node_uuid = node.get("uuid")
            if node_uuid:
                if node.get("type") == "group" or "children" in node:
                    groups.add(node_uuid)
                else:
                    elements.add(node_uuid)
            walk_outliner(node.get("children", []), elements, groups)


def validate_model(name: str, raw: bytes) -> list[str]:
    errors: list[str] = []
    try:
        model = json.loads(raw)
    except json.JSONDecodeError as exc:
        return [f"{name}: invalid JSON: {exc}"]

    element_ids = {item.get("uuid") for item in model.get("elements", []) if item.get("uuid")}
    outliner_elements: set[str] = set()
    group_ids: set[str] = set()
    walk_outliner(model.get("outliner", []), outliner_elements, group_ids)

    if not element_ids:
        errors.append(f"{name}: no cube elements found")
    missing = element_ids - outliner_elements
    if missing:
        errors.append(f"{name}: {len(missing)} cube(s) missing from outliner")

    animations = {a.get("name"): a for a in model.get("animations", [])}
    missing_animations = REQUIRED_ANIMATIONS - set(animations)
    if missing_animations:
        errors.append(f"{name}: missing animations: {', '.join(sorted(missing_animations))}")

    for animation_name, animation in animations.items():
        targets = set(animation.get("animators", {}).keys())
        unresolved = targets - group_ids
        if unresolved:
            errors.append(f"{name}: animation '{animation_name}' has {len(unresolved)} unresolved bone target(s)")

    if not errors:
        print(f"PASS {name}: {len(element_ids)} cubes, {len(group_ids)} bones/groups, "
              f"{len(animations)} animations; all targets resolve")
    return errors


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: python validate_blockbench_sources.py <models.zip|models-directory>")
        return 2

    source = Path(sys.argv[1])
    failures: list[str] = []
    found: set[str] = set()

    if source.is_file() and zipfile.is_zipfile(source):
        with zipfile.ZipFile(source) as archive:
            for item in archive.namelist():
                if item.endswith(".bbmodel"):
                    name = Path(item).stem.lower()
                    found.add(name)
                    failures.extend(validate_model(name, archive.read(item)))
    elif source.is_dir():
        for item in source.glob("*.bbmodel"):
            name = item.stem.lower()
            found.add(name)
            failures.extend(validate_model(name, item.read_bytes()))
    else:
        print("Input must be a ZIP archive or a directory containing .bbmodel files.")
        return 2

    missing_models = EXPECTED - found
    if missing_models:
        failures.append("Missing models: " + ", ".join(sorted(missing_models)))

    if failures:
        for failure in failures:
            print("FAIL " + failure)
        return 1

    print("All five Blockbench source models passed static validation.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

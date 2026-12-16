#!/usr/bin/env python3
"""Validate the official ItemsAdder Entity Model export output.

Usage:
  python validate_itemsadder_export.py <ItemsAdder/contents/christmas_pets>

The ItemsAdder extension controls the exact export paths. This validator accepts
both common content layouts and searches the namespace resourcepack tree rather
than assuming that the model folder sits directly under resourcepack/models.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

EXPECTED = {"rudolph", "snowman", "penguin", "santa", "nutcracker"}


def find_model_folder(namespace_root: Path, pet: str) -> Path | None:
    candidates = [
        namespace_root / "resourcepack" / "assets" / namespace_root.name / "models" / "entity" / pet,
        namespace_root / "resourcepack" / "models" / "entity" / pet,
    ]
    for candidate in candidates:
        if candidate.is_dir():
            return candidate

    # Fallback: locate an entity/<pet> folder below resourcepack.
    for candidate in (namespace_root / "resourcepack").rglob(pet):
        if candidate.is_dir() and candidate.parent.name == "entity":
            return candidate
    return None


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: python validate_itemsadder_export.py <christmas_pets namespace folder>")
        return 2

    root = Path(sys.argv[1])
    if not root.is_dir():
        print(f"FAIL: namespace folder not found: {root}")
        return 2

    yaml_files = list((root / "configs" / "entities").rglob("*.yml"))
    yaml_files += list((root / "configs" / "entities").rglob("*.yaml"))
    if not yaml_files:
        print("FAIL: no entity YAML found below configs/entities")
        return 1

    yaml_text = "\\n".join(p.read_text(encoding="utf-8") for p in yaml_files)
    missing_ids = sorted(
        name for name in EXPECTED
        if not re.search(rf"^  {re.escape(name)}:\\s*$", yaml_text, re.M)
    )
    if missing_ids:
        print("FAIL: entity IDs missing from YAML: " + ", ".join(missing_ids))
        return 1

    missing = []
    for pet in sorted(EXPECTED):
        folder = find_model_folder(root, pet)
        if folder is None:
            missing.append(pet)
            continue
        files = [p for p in folder.rglob("*") if p.is_file()]
        if not files:
            missing.append(pet)
            continue
        print(f"PASS {pet}: {len(files)} exported file(s) in {folder}")

    if missing:
        print("FAIL: exported model folders missing or empty: " + ", ".join(missing))
        print("Run the official ItemsAdder Entity Model Export for every pet first.")
        return 1

    projects = list(root.glob("*.iaentitymodel"))
    if len(projects) < len(EXPECTED):
        print(f"WARNING: found {len(projects)} editable .iaentitymodel project(s); expected {len(EXPECTED)}.")
    print("PASS: all five entity IDs and exported model folders are present.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

#!/usr/bin/env python3
"""Validate the official ItemsAdder Entity Model export output.

Usage:
  python validate_itemsadder_export.py <ItemsAdder/contents/christmas_pets>

The official extension writes model JSON under:
  <project folder>/resourcepack/assets/<namespace>/models/entity/<project name>/
and animation metadata alongside those models. Entity YAML is synchronized
inside the project folder. This checks actual exported artifacts, not only the
hand-authored YAML draft.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

EXPECTED = {"rudolph", "snowman", "penguin", "santa", "nutcracker"}


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: python validate_itemsadder_export.py <christmas_pets namespace folder>")
        return 2

    root = Path(sys.argv[1]).resolve()
    if not root.is_dir():
        print(f"FAIL: namespace folder not found: {root}")
        return 2

    yaml_files = list(root.rglob("*.yml")) + list(root.rglob("*.yaml"))
    yaml_files = [p for p in yaml_files if "resourcepack" not in p.parts]
    if not yaml_files:
        print("FAIL: no entity YAML found below namespace folder")
        return 1

    yaml_text = "\n".join(p.read_text(encoding="utf-8") for p in yaml_files)
    missing_ids = sorted(
        pet for pet in EXPECTED
        if not re.search(rf"^  {re.escape(pet)}:\s*$", yaml_text, re.M)
    )
    if missing_ids:
        print("FAIL: entity IDs missing from YAML: " + ", ".join(missing_ids))
        return 1

    failures = []
    for pet in sorted(EXPECTED):
        model_dir = root / "resourcepack" / "assets" / root.name / "models" / "entity" / pet
        if not model_dir.is_dir():
            failures.append(f"{pet}: model folder missing ({model_dir})")
            continue

        json_models = list(model_dir.glob("*.json"))
        metadata = model_dir / ".metadata"
        if not json_models:
            failures.append(f"{pet}: no exported bone model JSON files")
            continue
        if not metadata.is_file():
            failures.append(f"{pet}: animation .metadata file missing")
            continue

        print(f"PASS {pet}: {len(json_models)} model JSON file(s), animation metadata present")

    if failures:
        print("FAIL: official export artifacts incomplete:")
        for failure in failures:
            print("  - " + failure)
        return 1

    projects = list(root.rglob("*.iaentitymodel"))
    if len(projects) < len(EXPECTED):
        print(f"WARNING: found {len(projects)} editable .iaentitymodel project(s); expected {len(EXPECTED)}.")

    print("PASS: five entity IDs, model JSON exports, and animation metadata files are present.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

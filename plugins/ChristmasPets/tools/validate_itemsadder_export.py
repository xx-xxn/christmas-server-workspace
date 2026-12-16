#!/usr/bin/env python3
"""Validate ItemsAdder Entity Model export presence and ChristmasPets entity IDs.

Usage:
  python validate_itemsadder_export.py <ItemsAdder/contents/christmas_pets>

This intentionally does not pretend to perform the official Blockbench conversion.
It checks the artifacts created by the ItemsAdder Entity Model extension.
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

    root = Path(sys.argv[1])
    if not root.is_dir():
        print(f"FAIL: namespace folder not found: {root}")
        return 2

    entity_dir = root / "configs" / "entities"
    yaml_files = list(entity_dir.glob("*.yml")) + list(entity_dir.glob("*.yaml"))
    if not yaml_files:
        print(f"FAIL: no entity YAML found under {entity_dir}")
        return 1

    yaml_text = "\n".join(p.read_text(encoding="utf-8") for p in yaml_files)
    missing_ids = sorted(name for name in EXPECTED if not re.search(rf"^  {re.escape(name)}:\\s*$", yaml_text, re.M))
    if missing_ids:
        print("FAIL: entity IDs missing from YAML: " + ", ".join(missing_ids))
        return 1

    model_root = root / "resourcepack" / "models" / "entity"
    missing_models = sorted(name for name in EXPECTED if not (model_root / name).is_dir())
    if missing_models:
        print("FAIL: exported model folders missing: " + ", ".join(missing_models))
        print("Expected path: " + str(model_root))
        return 1

    missing_files = []
    for name in EXPECTED:
        folder = model_root / name
        files = [p for p in folder.rglob("*") if p.is_file()]
        if not files:
            missing_files.append(name)
    if missing_files:
        print("FAIL: empty model folders: " + ", ".join(missing_files))
        return 1

    project_files = list(root.glob("*.iaentitymodel"))
    if len(project_files) < len(EXPECTED):
        print(f"WARNING: found {len(project_files)} .iaentitymodel project(s); expected at least {len(EXPECTED)}.")
        print("Exported resource model folders exist, but keep one editable project per pet in the namespace folder.")

    print("PASS: five entity IDs and five exported model folders are present.")
    for name in sorted(EXPECTED):
        count = sum(1 for p in (model_root / name).rglob("*") if p.is_file())
        print(f"  {name}: {count} exported file(s)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

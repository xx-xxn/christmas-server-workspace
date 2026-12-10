"""Write ItemsAdder models and import the original rod assets from HeldModelFix 1.2.6."""
import argparse
import json
from pathlib import Path
import re
import zipfile

OLD_NAMESPACE = "christmas_season"
NEW_NAMESPACE = "winterfishing"
TIERS = {"SHELL": "조개류", "COMMON": "보통", "RARE": "희귀", "LEGENDARY": "전설", "MYTHIC": "신화"}


def yaml_string(value):
    return json.dumps(value, ensure_ascii=False)


def write(root, relative, data):
    destination = root / relative
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(data)


def export_model(archive, root, item):
    path = f"models/item/{item}.json"
    data = json.loads(archive.read(f"assets/{OLD_NAMESPACE}/{path}"))
    for layer, ref in data["textures"].items():
        namespace, texture = ref.split(":", 1)
        if namespace != OLD_NAMESPACE:
            continue
        relative = f"textures/{texture}.png"
        write(root, relative, archive.read(f"assets/{OLD_NAMESPACE}/{relative}"))
        data["textures"][layer] = f"{NEW_NAMESPACE}:{texture}"
    write(root, path, (json.dumps(data, indent=2) + "\n").encode())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("assets", type=Path)
    parser.add_argument("content", type=Path)
    options = parser.parse_args()
    source = Path(__file__).resolve().parents[1] / "src/main/java/kr/xmas/winterfishing/WinterFishing.java"
    species = re.findall(r'new Species\("([^"]+)", "([^"]+)", Material\.([A-Z_]+), Tier\.([A-Z]+)\)',
                         source.read_text())
    assert len(species) == 17
    lines = [
        "info:", f"  namespace: {NEW_NAMESPACE}", "items:", "  frost_rod:",
        '    name: "서리 낚싯대"', "    material: fishing_rod", "    lore:",
        '      - "겨울 수산물 전용 낚싯대"', '      - "일반 낚싯대와 동일하게 인챈트 가능"',
        "    graphics:", "      models:", "        normal: item/frost_rod", "        cast: item/frost_rod_cast",
    ]
    with zipfile.ZipFile(options.assets) as archive:
        export_model(archive, options.content, "frost_rod")
        export_model(archive, options.content, "frost_rod_cast")
        for item, name, material, tier in species:
            model = {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": f"{NEW_NAMESPACE}:item/{item}"},
            }
            write(options.content, f"models/item/{item}.json", (json.dumps(model, indent=2) + "\n").encode())
            lines.extend([f"  {item}:", f"    name: {yaml_string(name)}", f"    material: {material.lower()}"])
            if tier != "VANILLA":
                lines.extend(["    lore:", f"      - {yaml_string('겨울 낚시 · ' + TIERS[tier])}"])
            lines.extend(["    graphics:", f"      model: item/{item}"])
    write(options.content, "configs/winterfishing.yml", ("\n".join(lines) + "\n").encode())


if __name__ == "__main__":
    main()

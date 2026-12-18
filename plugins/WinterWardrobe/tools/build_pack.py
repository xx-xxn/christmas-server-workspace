"""Build the WinterWardrobe resource pack from its pixel palettes and cuboid models."""
import json
import random
import sys
from pathlib import Path
from PIL import Image

root = Path(sys.argv[1])
assets = root / "assets/winterwardrobe"
(root / "pack.mcmeta").write_text(json.dumps({"pack": {
    "description": "WinterWardrobe", "min_format": 75, "max_format": 75
}}))

palettes = {
    "pine": ("183626", "21472d", "2d5533", "38673b", "4b7545"),
    "gold": ("9d611e", "ba802a", "d29b32", "ebba50", "ffe38a"),
    "red": ("63232e", "862a36", "a23340", "b94049", "cb5156"),
    "cream": ("ac906a", "c2aa80", "dbc39a", "ead7aa", "f5e4bf"),
    "green": ("254635", "31583c", "3e6d45", "4e7c47", "689356"),
    "snow": ("a0b6c4", "b7cad4", "cfdee5", "e1edf0", "eff7f6"),
    "charcoal": ("191d24", "252933", "31353e", "3d4149", "50555c"),
    "carrot": ("a94a26", "bf591e", "d97424", "ec8a30", "ffac49"),
    "leather": ("272022", "362b28", "49382f", "5b4536", "694f3d"),
}
texture_dir = assets / "textures/item"
texture_dir.mkdir(parents=True, exist_ok=True)
for name, colors in palettes.items():
    rng = random.Random(name)
    palette = [tuple(bytes.fromhex(color)) for color in colors]
    image = Image.new("RGB", (16, 16), palette[2])
    for y in range(16):
        for x in range(16):
            bias = -1 if y >= 13 else 1 if y < 2 else 0
            if name == "pine":
                bias += -1 if (y + 2 * (x // 4)) % 6 == 4 else 0
            shade = rng.choices([0, 1, 2, 3, 4], [1, 5, 12, 6, 1])[0]
            image.putpixel((x, y), palette[min(4, max(0, shade + bias))])
    image.save(texture_dir / f"{name}.png")

def cube(color, start, stop):
    width, height, depth = (b - a for a, b in zip(start, stop))
    faces = {}
    for face, w, h in [
        ("north", width, height), ("south", width, height),
        ("east", depth, height), ("west", depth, height),
        ("up", width, depth), ("down", width, depth)
    ]:
        faces[face] = {"texture": f"#{color}", "uv": [0, 0, w, h]}
    return {"from": start, "to": stop, "faces": faces}

def save_model(name, elements, scale):
    for relative in ("models/item", "items"):
        (assets / relative).mkdir(parents=True, exist_ok=True)
    model = {
        "textures": {key: f"winterwardrobe:item/{key}" for key in palettes},
        "elements": elements,
        "display": {"fixed": {"rotation": [0, 180, 0]}, "gui": {"rotation": [26, 145 if name == "gift_backpack" else 30, 0],
                            "translation": [0, 0, 0], "scale": [scale] * 3}},
    }
    (assets / f"models/item/{name}.json").write_text(json.dumps(model, indent=2))
    (assets / f"items/{name}.json").write_text(json.dumps({"model": {
        "type": "minecraft:model", "model": f"winterwardrobe:item/{name}"
    }}, indent=2))

save_model("tree_hat", [
    cube("pine", [3, 7, 3], [13, 9, 13]),
    cube("pine", [4, 9, 4], [12, 12, 12]),
    cube("pine", [5.5, 12, 5.5], [10.5, 14, 10.5]),
    cube("gold", [7, 14, 7], [9, 16, 9]),
    cube("red", [4.5, 9.1, 11.9], [6, 10.7, 12.8]),
    cube("gold", [9.7, 10, 11.9], [11.1, 11.5, 12.8]),
    cube("red", [11.9, 9.5, 6], [12.8, 11, 7.5]),
    cube("gold", [4.5, 9.3, 3.2], [6, 10.8, 4.1]),
    cube("red", [8.5, 12.4, 5], [10, 13.7, 5.6]),
    cube("red", [7.5, 12.4, 10.4], [9, 13.7, 11]),
], 1.25)

save_model("snowman_hood", [
    cube("snow", [2, 5, 2], [3.8, 11.8, 13.8]),
    cube("snow", [12.2, 5, 2], [14, 11.8, 13.8]),
    cube("snow", [3.8, 5, 2], [12.2, 11.8, 3.8]),
    cube("snow", [3.8, 10.4, 3.8], [12.2, 12.4, 13.8]),
    cube("charcoal", [5.5, 10.9, 13.7], [6.4, 11.8, 14.15]),
    cube("charcoal", [9.6, 10.9, 13.7], [10.5, 11.8, 14.15]),
    cube("carrot", [7.4, 10.45, 13.7], [8.6, 11.1, 15.15]),
    cube("charcoal", [4.75, 12.4, 4.7], [11.25, 13.15, 11.2]),
    cube("red", [5.9, 13.15, 5.85], [10.1, 13.9, 10.05]),
    cube("charcoal", [5.9, 13.9, 5.85], [10.1, 16.1, 10.05]),
    cube("red", [2.8, 3.4, 2.8], [13.2, 4.5, 13.2]),
    cube("red", [9.4, 1.4, 12.4], [11.2, 3.4, 13.2]),
], .95)

save_model("gift_backpack", [
    cube("red", [3.5, 3.5, 4], [12.5, 11.5, 8.4]),
    cube("red", [3.2, 10.4, 3.8], [12.8, 11.8, 8.6]),
    cube("cream", [7.15, 3.45, 3.73], [8.85, 11.86, 8.65]),
    cube("cream", [3.42, 6, 3.72], [12.58, 7.1, 8.66]),
    cube("cream", [5.5, 11.83, 5], [7.75, 13.1, 6.25]),
    cube("cream", [8.25, 11.83, 5], [10.5, 13.1, 6.25]),
    cube("cream", [7.6, 11.83, 5.25], [8.4, 12.55, 6.1]),
    cube("green", [9.8, 3.1, 1.8], [14, 7.2, 4.4]),
    cube("gold", [11.55, 3.05, 1.7], [12.45, 7.32, 4.44]),
    cube("gold", [9.72, 4.4, 1.69], [14.08, 5.25, 4.45]),
    cube("leather", [4.1, 4.8, 8.4], [5.45, 11.7, 11.7]),
    cube("leather", [10.55, 4.8, 8.4], [11.9, 11.7, 11.7]),
], 1.1)

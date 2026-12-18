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
    "wood": ("38241d", "573823", "745037", "896244", "a67652"),
    "ice": ("255c81", "447da5", "62a6d0", "8bcde9", "b9e6f8"),
    "ice_light": ("779ab7", "9cbdd8", "bfdcf0", "d3e8f6", "effafb"),
    "teal": ("18454c", "216b72", "338d96", "59bfc8", "94e7e5"),
    "navy": ("182143", "222e54", "334579", "486196", "6c89b7"),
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

save_model("cosmetic_crate", [
    cube("navy", [2, 2, 2], [14, 11, 14]),
    cube("teal", [1.7, 10, 1.7], [14.3, 12, 14.3]),
    cube("gold", [6.65, 1.9, 1.6], [9.35, 12.2, 14.4]),
    cube("gold", [1.6, 1.95, 6.65], [14.4, 12.25, 9.35]),
    cube("gold", [5, 12.2, 7], [7.8, 14.1, 9]),
    cube("gold", [8.2, 12.2, 7], [11, 14.1, 9]),
], .95)


class Tool:
    """Build stepped silhouettes from a 40 × 40 grid with a depth per region."""

    def __init__(self):
        self.palette = {}
        self.mask = Image.new("P", (40, 40))

    def shape(self, color, depth, *points):
        from PIL import ImageDraw
        region = color, depth
        if region not in self.palette:
            self.palette[region] = len(self.palette) + 1
        ImageDraw.Draw(self.mask).polygon(points, fill=self.palette[region])

    def band(self, color, depth, left, top, right, bottom):
        self.shape(color, depth, (left, top), (right, top), (right, bottom), (left, bottom))

    def handle(self, x, top, grip):
        self.band("wood", 2.25, x - 2, top, x + 2, 36)
        self.band(grip, 2.65, x - 3, 26, x + 3, 35)
        for y in (27, 30, 33):
            self.shape("leather" if grip == "green" else "cream", 2.67,
                       (x - 3, y + 1), (x + 3, y), (x + 3, y + 1), (x - 3, y + 2))
        self.band("gold", 2.8, x - 3, 35, x + 3, 37)
        self.band("ice_light", 2.6, x - 3, 25, x + 3, 26)

    def write(self, name, cast=False):
        # Merge adjacent pixels with the same material and depth into cuboids.
        active = {}
        elements = []
        palette = {index: region for region, index in self.palette.items()}

        def emit(run, start, stop):
            x0, x1, index = run
            color, depth = palette[index]
            elements.append(cube(color, [x0 * .4, 16 - stop * .4, 8 - depth / 2],
                                 [x1 * .4, 16 - start * .4, 8 + depth / 2]))

        for y in range(41):
            runs = set()
            if y < 40:
                x = 0
                while x < 40:
                    index = self.mask.getpixel((x, y))
                    stop = x + 1
                    while stop < 40 and self.mask.getpixel((stop, y)) == index:
                        stop += 1
                    if index:
                        runs.add((x, stop, index))
                    x = stop
            for run in sorted(active.keys() - runs):
                emit(run, active.pop(run), y)
            for run in sorted(runs - active.keys()):
                active[run] = y

        save_model(name, elements, .92)
        path = assets / f"models/item/{name}.json"
        model = json.loads(path.read_text())
        model["display"] = {
            "gui": {"rotation": [12, -20, -34], "scale": [.87] * 3},
            "firstperson_righthand": {"rotation": [0, -75, 22], "translation": [1.1, 1.8, 1], "scale": [.65] * 3},
            "firstperson_lefthand": {"rotation": [0, 75, -22], "translation": [1.1, 1.8, 1], "scale": [.65] * 3},
            "thirdperson_righthand": {"rotation": [0, 90, -30], "translation": [0, 2.5, 1], "scale": [.85] * 3},
            "thirdperson_lefthand": {"rotation": [0, -90, 30], "translation": [0, 2.5, 1], "scale": [.85] * 3},
            "ground": {"translation": [0, 2, 0], "scale": [.45] * 3},
            "fixed": {"rotation": [0, 180, -25], "scale": [.8] * 3},
        }
        path.write_text(json.dumps(model, indent=2))
        if cast:
            # The cast model is selected by the vanilla fishing-rod hook state.
            (assets / "items/aurora_rod_cast.json").unlink()


sword = Tool()
sword.handle(20, 18, "red")
sword.shape("ice", 1.85, (20, 1), (25, 7), (25, 19), (22, 24), (18, 24), (15, 19), (15, 7))
sword.shape("ice_light", 2.12, (20, 1), (21, 8), (21, 21), (18, 23), (17, 17), (17, 7))
sword.shape("gold", 3.4, (20, 17), (22, 21), (29, 21), (24, 24), (26, 29),
            (20, 26), (14, 29), (16, 24), (11, 21), (18, 21))
sword.shape("cream", 3.42, (20, 18), (21, 22), (25, 22), (21, 24), (20, 26), (19, 23), (15, 22), (19, 22))
sword.band("red", 3, 19, 36, 21, 37)
sword.write("star_sword")

hoe = Tool()
hoe.handle(14, 12, "red")
hoe.shape("teal", 2.4, (10, 14), (12, 7), (16, 4), (29, 4), (33, 7),
          (33, 17), (30, 20), (29, 10), (16, 10), (15, 15))
hoe.shape("ice_light", 2.5, (12, 7), (16, 4), (29, 4), (33, 7), (33, 9), (29, 7), (15, 7))
hoe.band("gold", 2.95, 10, 13, 17, 16)
hoe.band("gold", 2.35, 18, 15, 19, 19)
hoe.shape("red", 2.6, (15, 18), (18, 19), (23, 17), (23, 20), (19, 21), (15, 20))
hoe.shape("gold", 2.9, (18, 20), (21, 20), (21, 23), (23, 24), (16, 24), (18, 22))
hoe.write("bell_hoe")

shovel = Tool()
shovel.handle(20, 15, "red")
shovel.shape("ice", 2.25, (20, 1), (24, 4), (29, 3), (29, 7), (33, 10),
             (30, 13), (31, 18), (27, 18), (23, 23), (17, 23), (13, 18), (9, 18),
             (10, 13), (7, 10), (11, 7), (11, 3), (16, 4))
shovel.shape("ice_light", 2.36, (20, 3), (22, 5), (22, 10), (29, 7), (30, 9),
             (24, 12), (29, 15), (27, 17), (22, 14), (22, 20), (19, 20), (19, 14),
             (13, 17), (11, 15), (17, 12), (11, 9), (12, 7), (19, 10), (19, 5))
shovel.shape("green", 2.69, (16, 24), (12, 23), (12, 21), (16, 21), (19, 24))
shovel.band("red", 2.95, 16, 22, 17, 23)
shovel.band("red", 2.95, 18, 23, 19, 24)
shovel.write("snow_shovel")

axe = Tool()
axe.handle(15, 5, "green")
axe.shape("gold", 2.6, (16, 10), (23, 7), (29, 3), (32, 2), (34, 8),
          (34, 18), (31, 24), (22, 21), (15, 16))
axe.shape("pine", 2.76, (16, 6), (20, 3), (25, 7), (28, 7), (25, 9),
          (31, 12), (27, 13), (31, 17), (29, 20), (23, 19), (17, 16))
axe.shape("ice_light", 2.8, (17, 6), (20, 3), (24, 6), (22, 7), (20, 6), (18, 8))
axe.shape("ice_light", 2.82, (23, 9), (26, 9), (30, 12), (27, 12), (24, 11))
axe.band("red", 3.03, 20, 13, 21, 14)
axe.band("red", 3.05, 23, 13, 24, 14)
axe.band("red", 3.06, 22, 15, 23, 16)
axe.write("fir_axe")

pick = Tool()
pick.handle(21, 3, "green")
pick.shape("ice", 2.25, (2, 16), (8, 10), (16, 4), (24, 4), (31, 8),
           (35, 14), (31, 13), (25, 10), (19, 9), (11, 12))
pick.shape("ice_light", 2.38, (3, 15), (8, 10), (16, 4), (24, 4), (31, 8),
           (34, 12), (29, 10), (23, 6), (16, 6), (9, 11))
pick.band("gold", 3.25, 18, 4, 24, 10)
pick.shape("ice_light", 3.4, (21, 5), (21, 9))
pick.shape("ice_light", 3.4, (19, 7), (23, 7))
pick.shape("ice_light", 3.4, (20, 6), (22, 8))
pick.shape("ice_light", 3.4, (20, 8), (22, 6))
pick.write("snowflake_pickaxe")


def make_rod(cast):
    rod = Tool()
    rod.handle(16, 20, "red")
    rod.shape("navy", 1.5, (14, 28), (14, 22), (16, 15), (19, 7), (23, 1),
              (25, 1), (21, 9), (18, 17), (17, 26))
    for x, y in [(17, 17), (19, 12), (21, 7)]:
        rod.shape("teal", 2.2, (x - 2, y), (x + 2, y - 1), (x + 2, y + 1), (x - 2, y + 2))
    rod.band("gold", 2.8, 18, 23, 23, 27)
    rod.shape("cream", 3.15, (20, 23), (21, 24), (23, 25), (21, 26), (20, 27), (19, 25))
    rod.band("gold", 2.5, 23, 26, 25, 28)
    if not cast:
        rod.band("cream", .55, 25, 2, 25, 12)
        rod.band("red", 2.65, 22, 13, 27, 18)
        rod.band("gold", 2.8, 24, 13, 25, 18)
        rod.band("ice_light", 2.82, 22, 13, 27, 14)
        rod.band("gold", 2.9, 23, 12, 26, 12)
    rod.write("aurora_rod_cast" if cast else "aurora_rod", cast=cast)


make_rod(False)
make_rod(True)
(assets / "items/aurora_rod.json").write_text(json.dumps({"model": {
    "type": "minecraft:condition",
    "property": "minecraft:fishing_rod/cast",
    "on_true": {"type": "minecraft:model", "model": "winterwardrobe:item/aurora_rod_cast"},
    "on_false": {"type": "minecraft:model", "model": "winterwardrobe:item/aurora_rod"},
}}, indent=2))

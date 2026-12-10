"""Build the ItemsAdder content from the original 1.6.0 WinterFarming asset ZIP."""
import argparse
import binascii
from io import BytesIO
import json
from pathlib import Path
import struct
import zipfile
import zlib

from harvest_art import harvest_sprite, seed_sprite

CROPS = {
    "radish": "겨울무",
    "cabbage": "배추",
    "frost_berry": "서리열매",
    "aurora_berry": "오로라열매",
    "crystal_root": "빙정근",
}
GRADES = {
    "common": "일반",
    "uncommon": "고급",
    "rare": "희귀",
    "heroic": "영웅",
    "legendary": "전설",
    "mythic": "신화",
}
STANDARD_GRADES = ("common", "uncommon", "heroic", "legendary")
FANTASY_GRADES = ("common", "rare", "heroic", "legendary", "mythic")
ASSETS = "assets/winterfarming/"
FIXED = {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}


def put(root, path, content):
    target = root / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(content)


def model(root, name, data):
    put(root, f"models/{name}.json", (json.dumps(data, indent=2) + "\n").encode())


def box(start, end, material, top=None):
    faces = {face: {"texture": "#" + material} for face in
             ("north", "south", "west", "east", "up", "down")}
    if top:
        faces["up"] = {"texture": "#" + top}
    return {"from": start, "to": end, "faces": faces}


BED_TEXTURES = {
        "soil": "winterfarming:block/tilled_soil",
        "side": "winterfarming:block/planter_wood",
        "rim": "winterfarming:block/planter_rim",
        "frost": "winterfarming:block/frost_rim",
        "frost_turn": "winterfarming:block/frost_rim_turn",
        "particle": "winterfarming:block/tilled_soil",
}


def bed(mask):
    start = [-.01 if mask & 4 else 0, 0, -.01 if mask & 1 else 0]
    end = [16.01 if mask & 8 else 16, 15.03, 16.01 if mask & 2 else 16]
    body = box(start, end, "side", "soil")
    for index, face in enumerate(("north", "south", "west", "east")):
        if not mask & (1 << index):
            body["faces"].pop(face)
    body["faces"]["up"]["uv"] = [0, 0, 16, 16]
    elements = [body]
    # North and south own the corners when a perpendicular rail is present.
    rails = [
        ([0, 15.03, 0], [16, 17.25, 1.5]),
        ([0, 15.03, 14.5], [16, 17.25, 16]),
        ([0, 15.03, 1.5 if mask & 1 else 0], [1.5, 17.25, 14.5 if mask & 2 else 16]),
        ([14.5, 15.03, 1.5 if mask & 1 else 0], [16, 17.25, 14.5 if mask & 2 else 16]),
    ]
    for index, (start, end) in enumerate(rails):
        if mask & (1 << index):
            long_x = index < 2
            rail = box(start, end, "rim", "frost" if long_x else "frost_turn")
            rail["faces"]["up"]["uv"] = [0, 0, 16, 2] if long_x else [0, start[2], 2, end[2]]
            for face in ("north", "south") if long_x else ("east", "west"):
                rail["faces"][face]["uv"] = [0, 0, 16, 3] if long_x else [start[2], 0, end[2], 3]
            elements.append(rail)
    return {"textures": BED_TEXTURES, "elements": elements, "display": FIXED}


def bed_corner():
    cap = box([7.25, 15.03, 7.25], [8.75, 17.25, 8.75], "rim", "frost")
    cap["faces"]["up"]["uv"] = [0, 0, 2, 2]
    for face in ("north", "south", "west", "east"):
        cap["faces"][face]["uv"] = [0, 0, 2, 3]
    return {"textures": BED_TEXTURES, "elements": [cap], "display": FIXED}


def mature_crop(crop):
    """Build the full-size harvest silhouettes from stepped, textured cuboids."""
    elements = []

    def part(x0, y0, z0, x1, y1, z1, material, top=None):
        elements.append(box([x0, y0, z0], [x1, y1, z1], material, top))

    if crop == "radish":
        part(4.25, 0, 4.4, 11.75, 1.4, 11.6, "radish_mature")
        part(3.8, 1.4, 4, 12.2, 3.5, 12, "radish_mature")
        part(4.6, 3.5, 4.75, 11.4, 4.2, 11.25, "radish_mature")
        part(7.3, 4.2, 7.25, 8.75, 10.7, 8.8, "leaf_dark", "leaf_pale")
        part(6.1, 9.3, 6.45, 8.22, 11.75, 8.4, "leaf", "leaf_pale")
        part(3.55, 7.2, 6.7, 7.35, 8.8, 8.35, "leaf")
        part(2.5, 7.75, 6.2, 4.55, 9.5, 8.3, "leaf", "leaf_pale")
        part(8.35, 7.65, 7.55, 12.45, 9.25, 9.25, "leaf")
        part(11.45, 8.2, 7.3, 13.6, 10.15, 9.5, "leaf", "leaf_pale")
        part(7.2, 6.7, 8.5, 9.05, 8.3, 12.05, "leaf")
        part(7, 7.2, 11.3, 9.25, 8.65, 13.5, "leaf", "leaf_pale")
        part(7.65, 8.25, 4.5, 9.35, 9.6, 7.65, "leaf")
        part(7.5, 8.8, 3.35, 9.5, 10.05, 5.45, "leaf", "leaf_pale")

    elif crop == "cabbage":
        part(3.5, 0, 4.5, 12.5, 2.75, 11.5, "leaf_dark", "leaf")
        part(4.5, .2, 3.5, 11.5, 3.2, 12.5, "leaf_dark", "leaf")
        part(4.75, 2.8, 4.75, 11.25, 5.55, 11.25, "leaf", "leaf_pale")
        part(5.3, 5.55, 5.3, 10.7, 6.65, 10.7, "leaf_pale")
        part(6.25, 6.65, 6.05, 9.75, 7.15, 9.95, "leaf_pale")
        part(2.05, 1.15, 5.35, 4.8, 4.2, 10.85, "leaf_dark", "leaf")
        part(2.65, 3.1, 5.9, 4.55, 5.35, 9.85, "leaf", "leaf_pale")
        part(11.2, 1.6, 5.1, 13.75, 4.15, 10.85, "leaf_dark", "leaf")
        part(11.5, 3.25, 6.1, 13.2, 5.55, 10.6, "leaf")
        part(5, 1, 11.1, 10.9, 3.45, 13.55, "leaf_dark", "leaf")
        part(5.7, 2.75, 11.45, 10.4, 4.55, 13.15, "leaf")
        part(5.2, 1.8, 2.4, 10.9, 4.4, 4.7, "leaf_dark", "leaf")
        part(5.75, 3.6, 2.85, 10.3, 5.15, 4.6, "leaf")
        part(3.8, 2.1, 10.35, 5.9, 3.75, 12.55, "leaf", "leaf_pale")
        part(10.2, 2.2, 3.65, 12.3, 3.9, 5.75, "leaf", "leaf_pale")

    elif crop == "frost_berry":
        part(7.4, 0, 7.4, 8.65, 11.8, 8.65, "stake")
        part(4.9, 0, 5.5, 11.1, 3.15, 10.5, "frost_leaf_dark", "frost_leaf")
        part(5.25, 2.8, 5.35, 10.75, 5.3, 10.65, "frost_leaf")
        part(6.2, 5.2, 6.3, 9.8, 7.1, 9.85, "frost_leaf_dark", "frost_leaf")
        for x, y, z, width, depth in (
            (2.6, 2.4, 5.35, 4.5, 2.25), (9.3, 2.1, 8.05, 4, 2.5),
            (5.2, 2.25, 9, 2.6, 4.45), (7.85, 2.65, 3, 2.25, 4.3),
            (4, 5.25, 7.3, 3.3, 1.85), (9.2, 5, 5.5, 3.4, 1.85),
            (6.4, 6.6, 8.2, 2.15, 3.35),
        ):
            part(x, y, z, x+width, y+1.15, z+depth, "frost_leaf", "frost_leaf_tip")
        for x, y, z, size in ((2.45, 4.05, 4.15, 3.15), (3.05, 3.25, 7.4, 3.4),
                               (10.85, 3.65, 6.8, 3.4), (9.95, 4.6, 10.25, 3.3),
                               (6, 3.35, 10.85, 3.2)):
            part(x, y, z, x+size, y+size, z+size, "frost_berry_ripe", "frost_berry_top")

    elif crop == "aurora_berry":
        part(7.4, 0, 7.4, 8.65, 15.15, 8.65, "stake")
        for x, y, z, tip in ((6.3,0,7.2,3.15),(7.5,2.6,8.45,5.2),(8.6,4.55,7.5,7.65),
                             (7.6,7.2,6.35,10.15),(6.3,9.7,7.35,12.8),(7.65,12.25,8.4,14.8)):
            part(x, y, z, x+1.65, tip, z+1.5, "leaf_dark", "leaf")
        for x, y, z, width in ((4.65,3.2,6.9,3.6),(8.95,5.9,8.75,4.35),
                                (3.4,9.35,6.3,5.1),(8.05,12.8,7.35,5.05)):
            part(x, y, z, x+width, y+1.15, z+2.25, "leaf", "leaf_pale")
            part(x+1, y+.6, z-.85, x+width-1, y+1.55, z+2.35, "leaf_pale")
            if y > 4:
                part(x+.12, y-2.1, z+.02, x+3.28, y, z+2.78, "aurora_berry", "aurora_berry_highlight")
                part(x+.46, y-3.7, z+.22, x+2.97, y-2.1, z+2.52, "aurora_shadow")
                part(x+.82, y-4.65, z+.54, x+2.55, y-3.7, z+2.18, "aurora_berry")

    else:
        part(8.5, 0, 9, 9.75, 11.8, 10.25, "stake")
        part(4.6, 0, 6.1, 11.5, 1.2, 10.7, "leaf_dark")
        for x, z, width, depth, y in (
            (2.3, 7.65, 5, 2, .55), (8.7, 8.25, 4.95, 2.1, .7),
            (6.65, 9.7, 2.2, 4, .82), (8.8, 4.7, 2.1, 3.9, .9)
        ):
            part(x, y, z, x+width, y+1, z+depth, "frost_leaf", "frost_leaf_tip")
        for x, z, width, height, lean in (
            (6.15, 4.8, 3.9, 11.85, .26), (3.7, 6.9, 2.85, 7.75, -.86),
            (9.4, 6.85, 2.75, 7.25, .74)
        ):
            part(x, 0, z, x+width, height*.6, z+width, "crystal_root")
            part(x+.22+lean*.35, height*.6, z+.2, x+width-.16+lean*.35,
                 height-2.1, z+width-.22, "crystal_root", "crystal_tip")
            part(x+.45+lean, height-2.1, z+.45, x+width-.45+lean,
                 height-.55, z+width-.45, "crystal_tip")
            part(x+.65+lean, height-.55, z+.62, x+width-.7+lean,
                 height, z+width-.67, "crystal_tip")

    return elements


def crop_model(crop, stage):
    palette = ("leaf", "leaf_dark", "leaf_pale", "radish", "unripe",
               "frost_berry", "aurora_berry", "aurora_shadow", "crystal_root", "crystal_tip",
               "frost_leaf", "frost_leaf_dark", "frost_leaf_tip", "frost_berry_top")
    if stage == 3:
        palette += {"radish": ("radish_mature",), "frost_berry": ("frost_berry_ripe",),
                    "aurora_berry": ("aurora_berry_highlight",)}.get(crop, ())
    textures = {name: f"winterfarming:block/plant_{name}" for name in palette}
    textures.update(stake="minecraft:block/stripped_spruce_log", particle=textures["leaf"])
    elements = []

    def add(start, end, material, top=None):
        elements.append(box(start, end, material, top))

    if stage == 3:
        return {"textures": textures, "elements": mature_crop(crop), "display": FIXED}

    if crop == "radish":
        shoulder = ((1, .6), (2.6, 2))[stage - 1] if stage else (0, 0)
        width, height = shoulder
        if stage:
            add([8-width/2, 0, 8-width/2], [8+width/2, height, 8+width/2], "radish")
        leaf_top = (2.8, 4, 6)[stage]
        add([7.5, height, 7.4], [8.65, leaf_top, 8.65], "leaf_dark")
        add([6.1-stage*.3, leaf_top-1.65, 7], [7.7, leaf_top-.25, 8.6], "leaf")
        add([8.6, leaf_top-1.3, 7.6], [10.1+stage*.25, leaf_top, 9.2], "leaf_pale")
        if stage >= 2:
            add([7.1, leaf_top-1, 5.8], [8.6, leaf_top+.1, 7.5], "leaf")
            add([7.7, leaf_top-1.35, 8.6], [9.2, leaf_top-.1, 10.9], "leaf")

    elif crop == "cabbage":
        if stage == 0:
            add([4.6, .1, 6.3], [8.3, 1.15, 8.4], "leaf")
            add([7.7, .25, 8.25], [11.15, 1.45, 10.05], "leaf_pale")
        else:
            radius = (0, 3.05, 4.7)[stage]
            rim = (0, 1.4, 2.45)[stage]
            add([8-radius, 0, 9-radius], [8+radius, rim, 7+radius], "leaf_dark", "leaf")
            add([9-radius, .15, 8-radius], [7+radius, rim+.25, 8+radius], "leaf", "leaf_pale")
            if stage >= 2:
                add([4.8, rim, 4.8], [11.2, rim+1, 11.2], "leaf")
                crown = rim+1.8
                add([5.45, rim+.25, 6.05], [10.65, crown, 10.0], "leaf_pale")
                add([6.0, rim+.2, 5.55], [10.0, crown-.18, 10.55], "leaf_pale")

    elif crop == "frost_berry":
        add([7.4, 0, 7.4], [8.65, 11.8, 8.65], "stake")
        radius = (1.8, 3.3, 4.4)[stage]
        canopy = (1.9, 4, 5.3)[stage]
        add([8-radius, 0, 6], [8+radius, canopy*.43, 10.65], "leaf_dark", "leaf")
        add([6.35, .2, 8-radius], [9.85, canopy*.57, 8+radius], "leaf_dark", "leaf")
        add([6, canopy*.36, 6.2], [10.45, canopy, 9.8], "leaf", "leaf_pale")
        if stage >= 2:
            add([8-radius, 1.45, 4.65], [6.4, canopy*.73, 8.9], "leaf")
            add([9.85, 1.7, 6.4], [8+radius, canopy*.85, 11.15], "leaf")
            for x, y, z in ((5.4, 3.1, 4.1), (9.6, 4.6, 8.7)):
                add([x, y, z], [x+1.25, y+1.25, z+1.25], "frost_berry")

    elif crop == "aurora_berry":
        add([7.4, 0, 7.4], [8.65, 15.15, 8.65], "stake")
        # A staircase of stems winds around the stake and sets the clusters apart vertically.
        shoots = ((6.1, 0, 7.2, 2.3), (7.5, 1.9, 8.8, 3.9),
                  (8.7, 3.6, 7, 5.55), (7.1, 5.2, 6, 7.2),
                  (6.2, 6.9, 7.2, 9.15), (7.5, 8.8, 8.7, 11.2))
        for x, y, z, tip in shoots[:(1, 4, 6)[stage]]:
            add([x, y, z], [x+1.45, tip, z+1.4], "leaf_dark", "leaf")
        add([4.95, .45, 7.15], [7.05, 1.4, 8.6], "leaf")
        if stage >= 1:
            add([9, 3.65, 6.5], [11, 4.55, 8.3], "leaf_pale")
        if stage >= 2:
            for x, y, z in ((4.25, 7.45, 6.5), (9.55, 9.45, 8.15)):
                add([x, y, z], [x+3.25, y+.8, z+2.05], "leaf", "leaf_pale")
                add([x+.65, y-1.3, z+.35], [x+1.9, y, z+1.6], "unripe")

    elif crop == "crystal_root":
        add([8.5, 0, 9], [9.75, 11.8, 10.25], "stake")
        reach = (3, 4.1, 5.15)[stage]
        h = (1, 2.2, 2.55)[stage]
        add([8-reach, .1, 8.65], [7.75, h, 10.4], "leaf_dark", "leaf")
        add([8.2, .1, 8.7], [8+reach, h, 10.8], "leaf_dark", "leaf")
        add([7.15, .12, 7.4], [8.85, h-.12, 8+reach], "leaf")
        if stage >= 1:
            add([9.35, .2, 6.2], [11.2, h+.45, 9.2], "leaf")
        if stage >= 2:
            add([6.05, 0, 5.35], [8.55, 1.35, 7.85], "crystal_root")
            add([6.43, 1.35, 5.72], [8.17, 2.15, 7.48], "crystal_tip")

    if crop == "frost_berry":
        rename = {"#leaf": "#frost_leaf", "#leaf_dark": "#frost_leaf_dark", "#leaf_pale": "#frost_leaf_tip"}
        for element in elements:
            for face in element["faces"].values():
                face["texture"] = rename.get(face["texture"], face["texture"])
    return {"textures": textures, "elements": elements, "display": FIXED}


def png(pixels):
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", binascii.crc32(kind + data))

    raw = b"".join(b"\0" + bytes(channel for pixel in row for channel in pixel) for row in pixels)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


def pixel_texture(color):
    return png([[(*color(x, y), 255) for x in range(16)] for y in range(16)])


def shade(color, amount):
    return tuple(max(0, min(255, channel + amount)) for channel in color)


def write_block_textures(root):
    def soil(x, y):
        rows = ((55, 35, 26), (83, 53, 36), (105, 70, 47), (81, 49, 34))
        # The first and last scanlines share a phase so furrows repeat without a cross seam.
        along = (0, 1, 2, 4, 4, 2, 0, -2, -2, -1, 2, 3, 2, 0, -1, 0)
        return shade(rows[x % 4], along[y] + ((x * 5) % 7 - 3))

    def wood(x, y):
        # Vertically cut honey-toned boards. The two tile edges use the same shade.
        boards = (-8, 3, 8, 2, -12, 1, 7, 2, -11, 0, 6, 3, -10, 5, 2, -8)
        grain = ((y * 7 + (x // 2) * 11) % 9 - 4) if x not in (0, 15) else 0
        knot = {(2, 6): -34, (3, 6): -15, (6, 11): -28, (10, 4): -31,
                (11, 4): -12, (13, 8): -26}.get((x, y), 0)
        return shade((173, 132, 73), boards[x] + grain + knot)

    def rim(x, y):
        fiber = (0, 3, 5, 1, -3, -4, -2, 0, 3, 4, 1, -3, -2, 1, 0, 0)
        return shade((151, 105, 55), (10, -3, -13)[y % 3] + fiber[x])

    def grain_top(x, y):
        return shade(rim(x, y), 25 - (y % 2) * 9 + (8 if x in (3, 4, 11) else 0))

    put(root, "textures/block/tilled_soil.png", pixel_texture(soil))
    put(root, "textures/block/planter_wood.png", pixel_texture(wood))
    put(root, "textures/block/planter_rim.png", pixel_texture(rim))
    put(root, "textures/block/frost_rim.png", pixel_texture(grain_top))
    put(root, "textures/block/frost_rim_turn.png", pixel_texture(lambda x, y: grain_top(y, x)))
    palettes = {
        "leaf": (53, 106, 53), "leaf_dark": (35, 77, 53), "leaf_pale": (117, 157, 73),
        "radish": (222, 228, 204), "unripe": (125, 176, 116),
        "frost_berry": (44, 96, 211), "aurora_berry": (181, 59, 202),
        "crystal_root": (54, 169, 150), "crystal_tip": (161, 240, 221),
        "aurora_shadow": (100, 43, 143),
        "frost_leaf": (59, 107, 104), "frost_leaf_dark": (36, 69, 72),
        "frost_leaf_tip": (75, 130, 121), "frost_berry_top": (128, 193, 250),
        "radish_mature": (233, 221, 177), "frost_berry_ripe": (66, 137, 224),
        "aurora_berry_highlight": (207, 98, 215),
    }
    for name, color in palettes.items():
        def plant(x, y):
            level = (x * 11 + y * 17 + (x ^ y) * 3) % 23 - 11
            if name.startswith("leaf") and (x+y) % 5 == 1:
                level += 15
            if name == "radish" and y > 12:
                return shade((192, 151, 147), level)
            if name in ("frost_berry", "aurora_berry", "crystal_root") and (2*x+y) % 9 < 2:
                level += 30
            return shade(color, level)
        put(root, f"textures/block/plant_{name}.png", pixel_texture(plant))


def hoe_texture():
    pixels = [[(0, 0, 0, 0) for _ in range(16)] for _ in range(16)]
    for y in range(5, 15):
        x = 15 - y
        pixels[y][x] = (103, 68, 51, 255)
        pixels[y][x + 1] = (161, 114, 78, 255)
    head = {
        1: [(9, 13)],
        2: [(8, 14)],
        3: [(7, 14)],
        4: [(7, 10), (13, 14)],
        5: [(7, 9), (13, 13)],
    }
    for y, ranges in head.items():
        for left, right in ranges:
            for x in range(left, right + 1):
                pixels[y][x] = (53, 111, 155, 255)
    for x, y in [(9, 2), (10, 2), (11, 2), (12, 2), (13, 2), (8, 3), (9, 3), (13, 3)]:
        pixels[y][x] = (134, 217, 240, 255)
    pixels[2][10] = (220, 250, 255, 255)

    return png(pixels)

def icon_bytes(crop, grade=None):
    output = BytesIO()
    harvest_sprite(crop, grade).save(output, format="PNG")
    return output.getvalue()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("assets", type=Path)
    parser.add_argument("content", type=Path)
    args = parser.parse_args()
    root = args.content
    entries = []

    def item(key, name, graphics, kind="model", material="paper", hidden=False):
        entries.extend((f"  {key}:", f"    name: {json.dumps(name, ensure_ascii=False)}",
                        f"    material: {material}", "    graphics:", f"      {kind}: {graphics}"))
        if hidden:
            entries.append("    show_in_gui: false")

    with zipfile.ZipFile(args.assets) as archive:
        for crop, label in CROPS.items():
            for stage in range(4):
                key = f"{crop}_stage_{stage}"
                model(root, f"block/{key}", crop_model(crop, stage))
                item(key, f"{label} {stage}단계", f"block/{key}", hidden=True)
            put(root, f"textures/item/{crop}.png", icon_bytes(crop))
            item(crop, label, f"item/{crop}", kind="texture")
            seed = f"{crop}_seeds"
            path = f"textures/item/{seed}.png"
            if crop in ("radish", "cabbage"):
                output = BytesIO()
                seed_sprite(crop).save(output, format="PNG")
                put(root, path, output.getvalue())
            else:
                put(root, path, archive.read(ASSETS + path))
            item(seed, label + " 씨앗", f"item/{seed}", kind="texture")
            grades = STANDARD_GRADES if crop in ("radish", "cabbage") else FANTASY_GRADES
            for grade in grades:
                grade_label = GRADES[grade]
                key = f"{crop}_grade_{grade}"
                put(root, f"textures/item/{key}.png", icon_bytes(crop, grade))
                item(key, f"★ {grade_label} {label}", f"item/{key}", kind="texture", hidden=True)

    write_block_textures(root)
    inventory_model = bed(15)
    inventory_model["parent"] = "minecraft:block/block"
    inventory_model["display"] = {}
    model(root, "block/frost_farmland", inventory_model)
    item("frost_farmland", "서리 경작지", "block/frost_farmland", material="dirt")
    for mask in range(16):
        key = f"frost_farmland_visual_{mask}"
        model(root, f"block/{key}", bed(mask))
        item(key, "서리 경작지 모델", f"block/{key}", hidden=True)
    model(root, "block/frost_farmland_corner_visual", bed_corner())
    item("frost_farmland_corner_visual", "서리 경작지 안쪽 모서리", "block/frost_farmland_corner_visual", hidden=True)
    put(root, "textures/item/frost_hoe.png", hoe_texture())
    item("frost_hoe", "서리 괭이", "item/frost_hoe", kind="texture", material="diamond_hoe")
    put(root, "configs/winterfarming.yml", ("info:\n  namespace: winterfarming\nitems:\n" + "\n".join(entries) + "\n").encode())


if __name__ == "__main__":
    main()

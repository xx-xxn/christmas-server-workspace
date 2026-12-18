"""Generate the Minecraft 1.21.11 machine and token resource pack."""
from pathlib import Path
import json
import math
import random
import sys
from PIL import Image, ImageDraw

root = Path(sys.argv[1])
namespace = root / "assets/winterroulette"
for folder in ("textures/item", "textures/gui", "models/item", "items", "font"):
    (namespace / folder).mkdir(parents=True, exist_ok=True)


def write(path, value):
    path.write_text(json.dumps(value, indent=2))


write(root / "pack.mcmeta", {"pack": {"description": "WinterRoulette", "min_format": 75, "max_format": 75}})
colours = {
    "wood": (88, 52, 31), "dark": (50, 29, 23), "pine": (32, 67, 45),
    "brass": (202, 152, 59), "red": (161, 42, 51), "snow": (221, 235, 242),
    "aqua": (88, 180, 191), "cream": (213, 187, 145), "black": (37, 33, 41),
}
for name, rgb in colours.items():
    rng = random.Random(name)
    tile = Image.new("RGB", (16, 16))
    for y in range(16):
        for x in range(16):
            d = rng.choice((-8, -5, -2, 0, 0, 2, 4, 7))
            if name in ("wood", "dark") and y in (4, 11):
                d -= 10
            tile.putpixel((x, y), tuple(max(0, min(255, channel + d)) for channel in rgb))
    if name == "aqua":
        draw = ImageDraw.Draw(tile)
        for ends in ((3,8,12,8), (8,3,8,12), (5,5,11,11), (5,11,11,5)):
            draw.line(ends, fill="#d9fbff")
    tile.save(namespace / f"textures/item/{name}.png")


def plane(name, point, stop):
    return {"from": point, "to": stop, "faces": {
        "south": {"uv": [0, 0, 16, 16], "texture": f"#{name}"}
    }}


def box(key, start, end):
    x, y, z = [min(16, b-a) for a, b in zip(start, end)]
    return {"from": start, "to": end, "faces": {
        direction: {"uv": [0, 0, w, h], "texture": f"#{key}"}
        for direction, w, h in (
            ("north", x, y), ("south", x, y), ("east", z, y), ("west", z, y),
            ("up", x, z), ("down", x, z)
        )
    }}


def save(name, elements):
    textures = {key: f"winterroulette:item/{key}" for key in (*colours, "wheel", "token")}
    write(namespace / f"models/item/{name}.json", {
        "textures": textures, "elements": elements,
        "display": {"fixed": {"rotation": [0, 180, 0]}}
    })
    write(namespace / f"items/{name}.json", {"model": {
        "type": "minecraft:model", "model": f"winterroulette:item/{name}"
    }})


def cabinet(issuer):
    parts = [
        box("dark", [.5, -8, 1], [15.5, -6, 15.5]),
        box("wood", [1, -6, 1.5], [15, 18, 13.2]),
        box("pine", [.8, -5.9, 2], [1.3, 17, 13]),
        box("pine", [14.7, -5.9, 2], [15.2, 17, 13]),
        box("pine", [2, -5.7, 13.15], [14, 5, 13.45]),
        box("dark", [1.75, 5.5, 13.18], [14.25, 16.5, 13.55]),
        box("aqua", [2, 5.75, 13.52], [14, 16.25, 13.67]),
        box("black" if not issuer else "aqua", [2.55, 6.25, 13.64], [13.45, 15.75, 13.8]),
        box("red", [1.1, -5.5, 13.4], [1.9, 16.8, 13.8]),
        box("red", [14.1, -5.5, 13.4], [14.9, 16.8, 13.8]),
    ]
    for x in (.85, 13.7):
        for y in (-6, 4, 16):
            parts.append(box("brass", [x, y, 13.75], [x+1.5, y+1.1, 14.03]))
    for level in range(4):
        inset = level * 1.8
        y = 17.2 + level * 1.45
        parts.extend([
            box("dark", [inset, y, .6], [16-inset, y+1.45, 14.1]),
            box("snow", [inset, y+1.1, .65], [16-inset, y+1.48, 14.14]),
        ])
    for i, x in enumerate(range(2, 14, 2)):
        parts.append(box("red" if i % 2 == 0 else "cream", [x, 17.15, 14.12], [x+2, 18.28, 14.45]))
    parts.extend([box("pine", [12, 19, 13.95], [14.3, 20.3, 14.7]),
                  box("red", [12.6, 18.8, 14.63], [13.5, 19.55, 15.15])])
    if issuer:
        parts.extend([
            box("red", [4, 3.15, 13.45], [12, 5, 14.25]),
            box("black", [4.8, 3.65, 14.24], [11.2, 4.5, 14.35]),
            box("wood", [3.6, -.4, 13.4], [12.4, .7, 15.85]),
            box("dark", [3.7, .5, 15.35], [12.3, 1.1, 16]),
            box("brass", [6.5, .7, 14.1], [9.5, 1.1, 15.25]),
        ])
    else:
        parts.extend([
            box("wood", [1.3, 3.6, 13.5], [14.7, 5.3, 16]),
            box("brass", [7.3, 15.75, 15.35], [8.7, 16.25, 15.78]),
            box("brass", [7.65, 15.33, 15.35], [8.35, 15.75, 15.78]),
        ])
        for x, colour in ((2.9, "red"), (6, "black"), (9.1, "brass")):
            parts.extend([box("dark", [x, 5.29, 14], [x+2, 5.5, 15.75]),
                          box(colour, [x+.25, 5.49, 14.25], [x+1.75, 6.05, 15.5])])
    return parts


save("cabinet", cabinet(False))
save("issuer", cabinet(True))

wheel = Image.new("RGBA", (128, 128))
for y in range(128):
    for x in range(128):
        dx, dy = x - 63.5, y - 63.5
        radius = math.hypot(dx, dy)
        if radius > 62:
            continue
        angle = math.atan2(dx, -dy)
        index = round(angle * 37 / math.tau) % 37
        if radius > 58 or radius < 10:
            rgb = (226, 175, 68)
        elif radius < 25:
            rgb = (47, 38, 41)
        else:
            rgb = (252, 194, 71) if index == 0 else (167, 38, 50) if index % 2 else (39, 36, 45)
        shade = 7 if (x + y) // 4 % 3 == 0 else 0
        wheel.putpixel((x, y), (*[min(255, c + shade) for c in rgb], 255))
wheel.save(namespace / "textures/item/wheel.png")
# Positive Z faces the pointer after the FIXED item transform cancels the item renderer's half-turn.
save("wheel", [plane("wheel", [3.6, 3.6, 8], [12.4, 12.4, 8])])

token = Image.new("RGBA", (32, 32))
draw = ImageDraw.Draw(token)
draw.ellipse((2, 2, 29, 29), fill="#aa6927", outline="#ffde7c", width=2)
draw.ellipse((5, 5, 26, 26), fill="#e7aa43", outline="#89501d")
for ends in ((8,16,23,16), (16,8,16,23), (11,11,21,21), (11,21,21,11)):
    draw.line(ends, fill="#fff0a0", width=2)
token.save(namespace / "textures/item/token.png")
write(namespace / "models/item/token.json", {"parent": "minecraft:item/generated",
    "textures": {"layer0": "winterroulette:item/token"}})
write(namespace / "items/token.json", {"model": {"type": "minecraft:model", "model": "winterroulette:item/token"}})

panel = Image.new("RGBA", (168, 140), "#17333b")
draw = ImageDraw.Draw(panel)
draw.rectangle((0, 0, 167, 139), outline="#613f28", width=5)
draw.rectangle((6, 6, 161, 133), outline="#81cbd5", width=2)
panel.alpha_composite(wheel.resize((120, 120), Image.Resampling.NEAREST), (24, 10))
draw.polygon(((76, 9), (92, 9), (84, 22)), fill="#f8cb6b")
panel.save(namespace / "textures/gui/wheel.png")
write(namespace / "font/arcade.json", {"providers": [{
    "type": "bitmap", "file": "winterroulette:gui/wheel.png", "ascent": 59,
    "height": 64, "chars": ["\ue001"],
}]})

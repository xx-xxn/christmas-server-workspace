"""Build the shop-only bitmap decorations. Labels use the client font."""
import json
import sys
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

from PIL import Image, ImageColor, ImageDraw

root = Path(sys.argv[1])
assets = root / "assets/wintershop"
(assets / "font").mkdir(parents=True, exist_ok=True)
(assets / "textures").mkdir(parents=True, exist_ok=True)

width = 130
palette = ("#c0a570", "#55505a", "#ebebeb", "#f6cd45", "#d58056", "#76a68b",
           "#dd3c32", "#426db7", "#4ed970", "#7ee0e5", "#655f64")
accents = ("#78b78b", "#c88379", "#8a8274")
cards = Image.new("RGBA", (width, len(palette) * len(accents) * 20))
draw = ImageDraw.Draw(cards)
for icon, base in enumerate(palette):
    rgb = ImageColor.getrgb(base)
    dark = tuple(round(channel * .59) for channel in rgb)
    shade = tuple(round(channel * .79) for channel in rgb)
    for index, accent in enumerate(accents):
        y = (icon * len(accents) + index) * 20
        draw.rectangle((0, y, width - 1, y + 19), fill="#221e19", outline="#c4ad79")
        draw.rectangle((2, y + 2, 19, y + 17), fill="#131210", outline="#665641")
        draw.line((22, y + 17, width - 4, y + 17), fill=accent)
        draw.polygon(((11, y + 4), (16, y + 7), (11, y + 10), (6, y + 7)), fill=base)
        draw.polygon(((6, y + 7), (11, y + 10), (11, y + 15), (6, y + 12)), fill=dark)
        draw.polygon(((11, y + 10), (16, y + 7), (16, y + 12), (11, y + 15)), fill=shade)
cards.save(assets / "textures/cards.png")
providers = [
    {"type": "bitmap", "file": "wintershop:cards.png", "height": 20, "ascent": 13,
     "chars": [chr(0xE100 + index) for index in range(len(palette) * len(accents))]},
    {"type": "space", "advances": {chr(0xE380 + shift): shift for shift in range(-150, 151)}},
]
(assets / "font/card.json").write_text(json.dumps({"providers": providers}), encoding="utf-8")
(root / "pack.mcmeta").write_text(json.dumps({"pack": {
    "description": "WinterShop cards", "min_format": [75, 0], "max_format": [75, 0],
}}), encoding="utf-8")
with ZipFile(root.parent / "WinterShop-ResourcePack-1.1.5.zip", "w", ZIP_DEFLATED) as archive:
    for file in sorted(root.rglob("*")):
        if file.is_file():
            archive.write(file, file.relative_to(root))

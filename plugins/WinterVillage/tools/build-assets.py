"""Generate original 16px ItemsAdder icons for the enabled village items."""
import sys
from tempfile import TemporaryDirectory
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from PIL import Image, ImageDraw

output = Path(sys.argv[1])
stage = int(sys.argv[2])
temp = TemporaryDirectory(prefix="wintervillage-assets-")
source = Path(temp.name)
content = source / "contents/wintervillage"
(content / "configs").mkdir(parents=True, exist_ok=True)
(content / "textures/item").mkdir(parents=True, exist_ok=True)

items = [
    ("return_scroll", "마을 귀환권", "#59b5eb"),
    ("protection_scroll", "인벤토리 보호권", "#b18be8"),
    ("supply_crate", "겨울 보급 상자", "#6ccef0"),
]
config = "info:\n  namespace: wintervillage\nitems:\n"
for item, label, accent in items[:stage]:
    icon = Image.new("RGBA", (16, 16))
    pen = ImageDraw.Draw(icon)
    if item == "supply_crate":
        pen.rectangle((1, 3, 14, 13), fill="#392c2a")
        pen.rectangle((2, 4, 13, 12), fill="#70534b")
        pen.rectangle((2, 4, 13, 7), fill="#926b58")
        pen.line((3, 4, 12, 4), fill="#d3f4ff")
        pen.line((3, 7, 12, 7), fill="#392c2a")
        pen.line((4, 9, 4, 12), fill="#493932")
        pen.line((11, 9, 11, 12), fill="#493932")
        pen.rectangle((6, 6, 9, 10), fill="#214956")
        pen.rectangle((7, 7, 8, 9), fill=accent)
    else:
        pen.polygon([(3, 1), (12, 1), (14, 3), (13, 5), (13, 12), (11, 14), (2, 14),
                     (1, 12), (3, 10), (3, 5), (1, 4), (1, 3)], fill="#71543c")
        pen.rectangle((4, 3, 11, 11), fill="#f0d499")
        pen.line((4, 3, 11, 3), fill="#ffe9b6")
        pen.line((3, 13, 10, 13), fill="#b28d5c")
        pen.line((4, 11, 11, 11), fill=accent, width=2)
        if item == "return_scroll":
            pen.polygon([(5, 7), (8, 4), (11, 7)], fill="#366787")
            pen.rectangle((6, 7, 10, 9), fill="#6595ad")
            pen.point((8, 9), fill="#36586d")
        else:
            pen.polygon([(5, 5), (11, 5), (10, 8), (8, 10), (6, 8)], fill="#634a89")
            pen.line((8, 6, 8, 8), fill="#ead8ff")
    icon.save(content / "textures/item" / f"{item}.png")
    config += f"  {item}:\n    name: '{label}'\n    material: paper\n    graphics:\n      texture: item/{item}\n"
(content / "configs/wintervillage.yml").write_text(config, encoding="utf8")
with ZipFile(output, "w", ZIP_DEFLATED) as archive:
    for path in sorted(content.rglob("*")):
        if path.is_file():
            archive.write(path, path.relative_to(source))

temp.cleanup()

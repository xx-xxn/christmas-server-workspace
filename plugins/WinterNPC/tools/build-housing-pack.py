"""Package the original 16px housing deed for ItemsAdder."""
from io import BytesIO
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile
import sys
from PIL import Image, ImageDraw

icon = Image.new("RGBA", (16, 16))
pen = ImageDraw.Draw(icon)
pen.polygon([(2, 1), (11, 1), (14, 4), (14, 12), (12, 14), (2, 14), (1, 12), (2, 10)],
            fill="#68462c")
pen.polygon([(3, 2), (10, 2), (13, 5), (13, 12), (11, 13), (2, 13), (3, 10)],
            fill="#edce90")
pen.line((10, 2, 10, 5, 13, 5), fill="#b18a54")
pen.rectangle((4, 5, 9, 10), outline="#896343")
pen.line((6, 5, 6, 10), fill="#a98255")
pen.line((4, 7, 9, 7), fill="#a98255")
pen.line((4, 9, 9, 9), fill="#a98255")
pen.rectangle((9, 10, 12, 13), fill="#722031")
pen.rectangle((10, 10, 11, 12), fill="#ca4b50")
pen.point((10, 10), fill="#f18b6b")
png = BytesIO()
icon.save(png, format="PNG")

config = """info:
  namespace: winterhousing
items:
  land_deed:
    name: 집문서
    material: paper
    lore:
      - '주택 구역의 청크 1개를 소유할 수 있습니다.'
    graphics:
      texture: item/land_deed
"""
with ZipFile(Path(sys.argv[1]), "w", ZIP_DEFLATED) as out:
    out.writestr("contents/winterhousing/configs/housing.yml", config)
    out.writestr("contents/winterhousing/textures/item/land_deed.png", png.getvalue())

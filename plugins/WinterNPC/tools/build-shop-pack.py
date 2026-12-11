"""Generate WinterShop's inventory title overlay and fixed-width pixel fonts."""
import json
from pathlib import Path
import sys
from PIL import Image, ImageDraw, ImageFont
from zipfile import ZipFile, ZIP_DEFLATED

root = Path(sys.argv[1])
ns = root / "assets/wintershop"
fonts = ns / "font"
textures = ns / "textures"
fonts.mkdir(parents=True, exist_ok=True)
textures.mkdir(parents=True, exist_ok=True)

def write_font(name, providers):
    (fonts / f"{name}.json").write_text(json.dumps({"providers": providers}, ensure_ascii=False), encoding="utf-8")

def card_panel(name):
    panel = Image.new("RGBA", (176, 126), "#152934")
    draw = ImageDraw.Draw(panel)
    draw.rectangle((1, 1, 174, 124), outline="#7494a3")
    draw.line((2, 23, 173, 23), fill="#7494a3")
    if name == "market":
        panel.paste((19, 24, 25, 241), (2, 2, 174, 124))
        for row in range(4):
            for x, right in ((5, 79), (95, 172)):
                y = 34 + 18 * row
                draw.rectangle((x, y, right, y + 17), fill=(42, 44, 40, 245))
                draw.line((x, y, right, y), fill="#c4ad80")
                draw.rectangle((x + 1, y + 1, x + 18, y + 17), fill="#141817")
                button = x + 38
                draw.rectangle((button, y + 8, right, y + 17), fill="#151c1b")
        for x in (79, 115, 151):
            draw.rectangle((x, 107, x + 19, 123), outline="#70664e", fill="#202521")
    if name == "confirm":
        draw.rectangle((3, 25, 172, 104), fill="#152934")
        draw.rectangle((6, 31, 169, 94), outline="#8bb7c5", fill="#1d3846")
        for x in (9, 27, 117, 135):
            draw.rectangle((x-2, 51, x+15, 69), outline="#698d9a", fill="#234756")
    draw.line((5, 106, 170, 106), fill="#a69774")
    panel.save(textures / f"{name}.png")
    write_font(name, [{"type":"bitmap", "file":f"wintershop:{name}.png", "height":126,"ascent":13,"chars":["\ue100"]}])

for display in ("market","confirm"):
    card_panel(display)

path = "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"
def atlas(name, chars, columns, width, font_size):
    rows = [chars[i:i+columns] for i in range(0, len(chars), columns)]
    rows[-1] = rows[-1].ljust(columns, "\x00")
    image = Image.new("RGBA", (columns*width, len(rows)*9))
    font = ImageFont.truetype(path, font_size, index=1)
    draw = ImageDraw.Draw(image)
    for r,row in enumerate(rows):
        for c,ch in enumerate(row):
            if ch == "\x00":
                continue
            x,y = c*width,r*9
            mask = Image.new("L", (width-1,9))
            accent = ImageDraw.Draw(mask)
            box = font.getbbox(ch)
            accent.text(((width-1-box[2]+box[0])//2-box[0], (8-box[3]+box[1])//2-box[1]), ch, font=font, fill=255)
            ink = Image.new("RGBA", mask.size, "white")
            ink.putalpha(mask.point(lambda p: 255 if p >= 110 else 0))
            image.alpha_composite(ink,(x,y))
            # Keep the width constant so position changes do not depend on the label.
            draw.point((x+width-1,y+8),fill=(255,255,255,1))
    image.save(textures/f"{name}.png")
    return rows

ascii_chars = "".join(chr(i) for i in range(32,127))
hangul = "".join(chr(i) for i in range(0xac00,0xd7a4))
ascii_rows = atlas("latin", ascii_chars, 16, 5, 8)
hangul_rows = atlas("hangul", hangul, 112, 8, 8)
for y in (5, 34, 35, 42, 43, 52, 53, 56, 61, 71, 77, 79, 89, 97, 110):
    write_font(f"line_{y}", [
        {"type":"bitmap","file":"wintershop:latin.png","height":9,"ascent":13-y,"chars":ascii_rows},
        {"type":"bitmap","file":"wintershop:hangul.png","height":9,"ascent":13-y,"chars":hangul_rows},
    ])
write_font("space",[{"type":"space","advances":{chr(0xe200+i+300):i for i in range(-300,301)}}])
(root/"pack.mcmeta").write_text(json.dumps({"pack":{"description":"WinterNPC shop UI · 1.21.11","min_format":[75,0],"max_format":[75,0]}}))
with ZipFile(root.parent/"WinterShop-ResourcePack.zip","w",ZIP_DEFLATED) as archive:
    for file in sorted(root.rglob("*")):
        if file.is_file():
            archive.write(file,file.relative_to(root))

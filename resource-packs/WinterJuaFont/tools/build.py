from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import json
import urllib.request
import hashlib
root=Path(__file__).resolve().parents[1]
pack=root/'pack'
font=pack/'assets/winterfont/font/jua.ttf'
if not font.exists():
    font.parent.mkdir(parents=True,exist_ok=True)
    urllib.request.urlretrieve('https://raw.githubusercontent.com/google/fonts/main/ofl/jua/Jua-Regular.ttf',font)
assert hashlib.sha256(font.read_bytes()).hexdigest()=='769677aef240bfc3b9965f2b50748075bff885e6c6992fc591a3fb268279f898', '원본 주아체 파일 검증 실패'
provider={'type':'ttf','file':'winterfont:jua.ttf','shift':[0,1],'size':11,'oversample':3,'skip':'\u0000\u0020\u200c\u200d'}
(pack/'assets/minecraft/font/default.json').write_text(json.dumps({'providers':[provider,{'type':'reference','id':'minecraft:include/space'},{'type':'reference','id':'minecraft:include/default','filter':{'uniform':False}},{'type':'reference','id':'minecraft:include/unifont'}]},ensure_ascii=False,indent=2))
(pack/'pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':75,'description':'겨울 서버 전체 글꼴 · 주아체'}},ensure_ascii=False,indent=2))
out=root.parents[1]/'artifacts/WinterJuaFont-1.0.0-MC1.21.11.zip'
with ZipFile(out,'w',ZIP_DEFLATED,compresslevel=9) as z:
 for f in sorted(pack.rglob('*')):
  if f.is_file():z.write(f,f.relative_to(pack))
with ZipFile(out) as z:
 assert z.testzip() is None
 assert json.loads(z.read('assets/minecraft/font/default.json'))['providers'][0]==provider
print(out)

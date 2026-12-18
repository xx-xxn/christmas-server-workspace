from pathlib import Path
import json,zipfile
root=Path(__file__).resolve().parents[2]
manifest=Path(__file__).with_name("modrinth.index.json")
output=root/"artifacts/Christmas-Client-1.0.4-MC1.21.11.mrpack"
with zipfile.ZipFile(output,"w",zipfile.ZIP_DEFLATED) as z:
    z.writestr("modrinth.index.json",manifest.read_text())
    for name in ["WinterShopClient-1.2.3.jar","WinterBoardClient-1.0.1.jar"]:
        z.write(root/"artifacts"/name,"overrides/mods/"+name)
with zipfile.ZipFile(output) as z:
    assert z.testzip() is None
    assert len(json.loads(z.read("modrinth.index.json"))["files"])==17
print(output)

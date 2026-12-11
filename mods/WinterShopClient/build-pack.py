"""Create the Modrinth instance pack from the remapped client jar."""
import argparse
import json
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

parser = argparse.ArgumentParser()
parser.add_argument("jar", type=Path)
parser.add_argument("output", type=Path)
args = parser.parse_args()

index = {
    "formatVersion": 1,
    "game": "minecraft",
    "versionId": "1.2.0",
    "name": "WinterShop Client",
    "summary": "WinterShop screen for the Christmas Paper server.",
    "dependencies": {"minecraft": "1.21.11", "fabric-loader": "0.18.4"},
    "files": [{
        "path": "mods/fabric-api-0.141.4+1.21.11.jar",
        "hashes": {
            "sha1": "13d3885dfec40313e2b3bf9ee639353272b9b48a",
            "sha512": (
                "c092d48c6453bec3264f80f6a35bb334aba3112b5cd6c0e0b2676ce4d81e702cb1"
                "e522337f3a732348e757cc2226da3c601a314ae8766334f16af71a13bcc98d"
            ),
        },
        "fileSize": 2413332,
        "env": {"client": "required", "server": "unsupported"},
        "downloads": ["https://cdn.modrinth.com/data/P7dR8mSH/versions/5zJNhXV2/fabric-api-0.141.4%2B1.21.11.jar"],
    }],
}
with ZipFile(args.jar) as jar:
    metadata = json.loads(jar.read("fabric.mod.json"))
    if metadata["id"] != "wintershop" or metadata["version"] != index["versionId"]:
        parser.error("Expected the remapped WinterShop Client 1.2.0 jar")

with ZipFile(args.output, "w", ZIP_DEFLATED) as pack:
    pack.writestr("modrinth.index.json", json.dumps(index, indent=2))
    pack.write(args.jar, f"overrides/mods/{args.jar.name}")

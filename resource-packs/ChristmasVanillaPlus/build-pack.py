"""Convert the supplied ChristmasVanillaPlus pack using the 1.21.11 client asset index."""
from collections import Counter
from io import BytesIO
import json
from pathlib import Path
import sys
from zipfile import ZIP_DEFLATED, ZipFile
from PIL import Image

ENTITY_RENAMES = {
    "blaze/blaze": "blaze",
    "enchantment/enchanting_table_book": "enchanting_table_book",
    "shield/shield_base_nopattern": "shield_base_nopattern",
    "snow_golem/snow_golem": "snow_golem",
    "trident/trident": "trident",
    "trident/trident_riptide": "trident_riptide",
    **{f"llama/llama_{color}": f"llama/{color}" for color in ("brown", "creamy", "gray", "white")},
}


def asset(ref, directory, extension):
    namespace, separator, name = ref.partition(":")
    if not separator:
        namespace, name = "minecraft", namespace
    return f"assets/{namespace}/{directory}/{name}.{extension}"


def references(data):
    if isinstance(data, list):
        for item in data:
            yield from references(item)
    elif isinstance(data, dict):
        for key, value in data.items():
            if key in ("parent", "model") and isinstance(value, str) and not value.startswith("builtin/"):
                yield asset(value, "models", "json")
            elif key == "textures":
                for ref in value.values():
                    if not ref.startswith("#"):
                        yield asset(ref, "textures", "png")
            else:
                yield from references(value)


def main():
    source, client, target = map(Path, sys.argv[1:])
    with ZipFile(source) as archive, ZipFile(client) as vanilla:
        version = json.loads(vanilla.read("version.json"))
        assert version["id"] == "1.21.11", version["id"]
        format_number = [version["pack_version"][f"resource_{key}"] for key in ("major", "minor")]
        base = set(vanilla.namelist())
        assets = {name: archive.read(name) for name in archive.namelist() if name.startswith("assets/")
                  and not name.endswith("/")}
        dependencies = {ref for name, raw in assets.items() if name.endswith(".json")
                        for ref in references(json.loads(raw))}
        remapped = {}
        for old, new in ENTITY_RENAMES.items():
            old = f"assets/minecraft/textures/entity/{old}.png"
            new = f"assets/minecraft/textures/entity/{new}.png"
            assert new in base and new not in assets, new
            assert Image.open(BytesIO(assets[old])).size == Image.open(BytesIO(vanilla.read(new))).size, new
            assets[new] = assets.pop(old)
            remapped[old] = new

        # Keep files used by the client's vanilla assets, plus namespaced and referenced custom assets.
        removed = sorted(name for name in assets if name.startswith("assets/minecraft/")
                         and name not in base and name not in dependencies
                         and not (name.endswith(".mcmeta") and (name.removesuffix(".mcmeta") in base
                                  or name.removesuffix(".mcmeta") in dependencies)))
        for name in removed:
            del assets[name]

        unresolved = dependencies - (assets.keys() | base)
        assert not unresolved, sorted(unresolved)
        for name, raw in assets.items():
            if name.endswith(".png"):
                with Image.open(BytesIO(raw)) as image:
                    image.verify()
            elif name.endswith((".mcmeta", ".json")):
                json.loads(raw)
        for name, raw in assets.items():
            if not name.startswith("assets/minecraft/blockstates/"):
                continue
            definition, original = json.loads(raw), json.loads(vanilla.read(name))
            if "variants" in original and "variants" in definition:
                assert set(original["variants"]) <= set(definition["variants"]), name
            elif set(original.get("variants", {})) == {""} and "multipart" in definition:
                assert any("when" not in entry and entry["apply"] == original["variants"][""]
                           for entry in definition["multipart"]), name
            elif "multipart" in original:
                # The shelf override retains the full facing and slot condition set.
                wanted = Counter(json.dumps(entry.get("when"), sort_keys=True) for entry in original["multipart"])
                provided = Counter(json.dumps(entry.get("when"), sort_keys=True) for entry in definition["multipart"])
                assert not wanted - provided, name

        manifest = {"pack": {"description": "ChristmasVanillaPlus Season 0.3.0 | Minecraft Java 1.21.11",
                             "min_format": format_number, "max_format": format_number}}
        summary = f"""ChristmasVanillaPlus Season 0.3.0 · Minecraft Java 1.21.11

설치
이 ZIP을 풀지 않고 Minecraft 1.21.11 클라이언트의 resourcepacks 폴더에 넣습니다.
게임 설정에서 리소스팩을 활성화합니다.
서버에 ItemsAdder 팩이 있다면 우선 이 ZIP을 별도 클라이언트 팩으로 적용해 확인하세요.

변경
팩 형식: 75.0
1.21.11 경로로 바꾼 엔티티·장비 텍스처: {len(remapped)}개
1.21.11에 대응 경로가 없고 모델에서도 사용하지 않는 파일: {len(removed)}개 제외
원본 블록·아이템 그림과 지원되는 기본 화면 리소스를 유지했습니다.
원본 첨부 ZIP과 ItemsAdder 서버 팩에는 변경을 가하지 않았습니다.

검증
공식 1.21.11 클라이언트 파일과 경로, 이식한 PNG 크기, JSON 및 모델 참조를 점검했습니다.
실제 클라이언트 렌더링은 확인하지 않았습니다.
"""
        report = {"version": version["id"], "format": format_number, "asset_count": len(assets),
                  "remapped": remapped, "excluded": removed}
        with ZipFile(target, "w", ZIP_DEFLATED) as package:
            package.writestr("pack.mcmeta", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
            package.writestr("pack.png", archive.read("pack.png"))
            package.writestr("README_KO.txt", summary)
            for name, data in sorted(assets.items()):
                package.writestr(name, data)
    with ZipFile(target) as package:
        assert package.testzip() is None
    target.with_suffix(".audit.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")
    print(f"{version['id']} / {len(assets)} assets / {len(remapped)} remapped / {len(removed)} removed")


if __name__ == "__main__":
    main()

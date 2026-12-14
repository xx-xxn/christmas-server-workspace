# Christmas 서버 작업공간

기준 환경은 **Minecraft Java 1.21.11 · Paper · Java 21 · ItemsAdder 4.0.18**입니다.
다른 ChatGPT, Codex 또는 Claude에서 작업할 때는 저장소 접근 권한을 가진 GitHub 계정을 연결하고, [AGENTS.md](AGENTS.md)와 [인수인계](docs/HANDOFF.md)를 먼저 읽도록 요청하세요.

| 작업물 | 소스 | 설치본 |
| --- | --- | --- |
| WinterFarming 2.1.6 | [plugins/WinterFarming](plugins/WinterFarming) | [ZIP](artifacts/WinterFarming-2.1.6-Paper-ItemsAdder.zip) |
| WinterFishing 1.3.0 Original Art | [plugins/WinterFishing](plugins/WinterFishing) | [ZIP](artifacts/WinterFishing-1.3.0-Original-Art-Full.zip) |
| WinterNPC 1.4.1 + 상점 UI | [plugins/WinterNPC](plugins/WinterNPC) | [JAR](artifacts/WinterNPC-1.4.1.jar) |
| WinterHousing 1.0.0 | [plugins/WinterNPC](plugins/WinterNPC) | [ItemsAdder 팩](artifacts/WinterHousing-ItemsAdder-1.0.0.zip) |
| WinterTPA 1.0.0 | [plugins/WinterTPA](plugins/WinterTPA) | [JAR](artifacts/WinterTPA-1.0.0.jar) |
| WinterVillage 1.2.1 | [plugins/WinterVillage](plugins/WinterVillage) | [JAR](artifacts/WinterVillage-1.2.1.jar) · [ItemsAdder](artifacts/WinterVillage-ItemsAdder-1.2.0.zip) |
| WinterShop Client 1.2.0 | [mods/WinterShopClient](mods/WinterShopClient) | [Modrinth 팩](artifacts/WinterShop-Client-1.2.0.mrpack) |
| WinterEconomy 1.0.1 | [plugins/WinterEconomy](plugins/WinterEconomy) | [ZIP](artifacts/WinterEconomy-1.0.1.zip) |
| ChristmasVanillaPlus 0.3.0 · 1.21.11 이식 | [resource-packs/ChristmasVanillaPlus](resource-packs/ChristmasVanillaPlus) | [바닐라 랜턴 버전](artifacts/ChristmasVanillaPlus-Season-0.3.0-MC1.21.11-Vanilla-Lanterns.zip) |
| WinterBoard 1.0.0 | [Paper 플러그인](plugins/WinterBoard) · [Fabric 모드](mods/WinterBoardClient) | [설치 ZIP](artifacts/WinterBoard-1.0.0.zip) |
| WinterItemCleanup 1.0.0 | [plugins/WinterItemCleanup](plugins/WinterItemCleanup) | [JAR](artifacts/WinterItemCleanup-1.0.0.jar) |
| WinterSpawn 건축 | [건축 설치 파일 목록](docs/HANDOFF.md#스폰-건축) | [스키매틱 모음](artifacts) |

각 소스 폴더의 README에 빌드와 사용 방법이 있습니다. 배포한 ZIP의 품목과 텍스처가 기준입니다.
ItemsAdder와 Paper는 프로젝트에 포함하지 않았습니다. Paper API는 Maven에서 받아오고, ItemsAdder는 사용 권한이 있는 JAR을 각자의 Maven 로컬 저장소에 등록하세요.

```sh
mvn install:install-file -Dfile=/path/ItemsAdder_4.0.18.jar -DgroupId=dev.lone -DartifactId=itemsadder -Dversion=4.0.18 -Dpackaging=jar
mvn -f plugins/WinterEconomy/pom.xml install
mvn -f plugins/WinterNPC/pom.xml package
```

원본 그림에서 새로 생성해야 할 때 쓰는 자료는 `inputs/`에 있습니다. 설치와 재현을 위한 ZIP 검증값은 [SHA256SUMS](SHA256SUMS)에 있습니다.

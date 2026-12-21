# Christmas 서버 작업공간

최신 작업물을 모은 저장소입니다. 구버전 배포본과 이전 건축 시안을 정리했습니다.

현재 배포 파일은 **Minecraft Java 1.21.11 · Paper · Java 21 · ItemsAdder 4.0.18** 기준입니다.
새 작업 지침의 Java 26.3과 기존 배포본의 호환성은 구분해야 합니다. 이번 정리는 기존 바이너리의 버전 변경을 포함하지 않습니다.

| 항목 | 소스 | 최종 설치본 |
| --- | --- | --- |
| WinterHousingShare 1.0.0 | [plugins/WinterHousingShare](plugins/WinterHousingShare) | [JAR](artifacts/WinterHousingShare-1.0.0.jar) |
| WinterNPC 1.4.7 | [plugins/WinterNPC](plugins/WinterNPC) | [다운로드](artifacts/WinterNPC-1.4.7.jar) |
| WinterEconomy 1.0.2 | [plugins/WinterEconomy](plugins/WinterEconomy) | [다운로드](artifacts/WinterEconomy-1.0.2.jar) |
| WinterTPA 1.0.1 | [plugins/WinterTPA](plugins/WinterTPA) | [다운로드](artifacts/WinterTPA-1.0.1.jar) |
| WinterVillage 1.2.3 | [plugins/WinterVillage](plugins/WinterVillage) | [다운로드](artifacts/WinterVillage-1.2.3-Supply-Crate.zip) |
| WinterIdentity 1.1.1 | [plugins/WinterIdentity](plugins/WinterIdentity) | [다운로드](artifacts/WinterIdentity-1.1.1.jar) |
| WinterVillagerGuard 1.0.0 | [plugins/WinterVillagerGuard](plugins/WinterVillagerGuard) | [다운로드](artifacts/WinterVillagerGuard-1.0.0.jar) |
| WinterItemCleanup 1.0.0 | [plugins/WinterItemCleanup](plugins/WinterItemCleanup) | [다운로드](artifacts/WinterItemCleanup-1.0.0.jar) |
| WinterFarming 2.1.7 | [plugins/WinterFarming](plugins/WinterFarming) | [다운로드](artifacts/WinterFarming-2.1.7-Paper-ItemsAdder.zip) |
| 감자 박스·당근 박스 1.0.0 | [조합과 등록](plugins/WinterFarming/PRODUCE-BOXES.md) | [ItemsAdder ZIP](artifacts/WinterFarming-Produce-Boxes-1.0.0.zip) |
| WinterFishing 1.3.0 Original Art | [plugins/WinterFishing](plugins/WinterFishing) | [다운로드](artifacts/WinterFishing-1.3.0-Original-Art-Full.zip) |
| WinterBoard 1.1.0 | [plugins/WinterBoard](plugins/WinterBoard) | [다운로드](artifacts/WinterBoard-1.1.0.zip) |
| WinterShop Client 1.2.3 | [mods/WinterShopClient](mods/WinterShopClient) | [다운로드](artifacts/WinterShop-Client-1.2.3.mrpack) |
| 주아체 통합 리소스팩 | [resource-packs/WinterJuaFont](resource-packs/WinterJuaFont) | [다운로드](artifacts/ChristmasVanillaPlus_ItemsAdder_Jua_1.21.11-Produce-Boxes.zip) |

참가자용 최적화 통합팩은 [Christmas Client 1.0.4](artifacts/Christmas-Client-1.0.4-MC1.21.11.mrpack)입니다. [설치 안내](modpacks/ChristmasClient/README.md)를 참고하세요.

전체 배포 목록은 [LATEST.json](LATEST.json), 설치·인수인계는 [docs/HANDOFF.md](docs/HANDOFF.md)를 확인하세요.
건축은 [현재 스폰 ZIP](winter_spawn_current.zip)과 artifacts의 New-Village 구성품을 보존했습니다.
소스·설정·제작 도구와 재현에 사용하는 inputs 원본은 보존했습니다.
배포 파일 검증값은 [SHA256SUMS](SHA256SUMS)에 있습니다.

사이트 재제작 시 [사이트 인수인계](docs/SITE-HANDOFF.md)와 LATEST.json을 기준으로 다운로드 목록을 구성하세요.
기존 공개 사이트는 별도 저장소 christmas-vanilla-plus에 있으며 이번 정리는 해당 사이트를 변경하지 않습니다.

최신 실서버 운영 현황과 플레이 규칙은 [실서버 운영 현황](docs/LIVE-SERVER.md)을 확인하세요.

## 빌드

각 소스 폴더의 README를 참고하세요. ItemsAdder와 Paper 본체는 포함하지 않습니다.

```sh
mvn install:install-file -Dfile=/path/ItemsAdder_4.0.18.jar -DgroupId=dev.lone -DartifactId=itemsadder -Dversion=4.0.18 -Dpackaging=jar
mvn -f plugins/WinterEconomy/pom.xml install
mvn -f plugins/WinterNPC/pom.xml package
```

# ChristmasPets 0.1.0-SNAPSHOT

Paper 1.21.11 / Java 21 / ItemsAdder 4.0.18용 크리스마스 펫 관리 플러그인 초안입니다.

## 현재 포함된 기능

- ItemsAdder 4.x `CustomEntity` API를 통한 커스텀 엔티티 소환
- 플레이어 UUID 기준 펫 소유권 저장
- 플레이어별 활성 펫 1마리 제한
- 소환·회수·목록·관리자 지급 명령
- 플레이어 뒤따라가기, 거리 초과 시 따라잡기 텔레포트
- 펫 피해 및 타깃팅 방지
- 소유자 우클릭 시 특수 애니메이션 요청
- idle / walk / special 애니메이션 상태 전환
- 소유권과 활성 엔티티 UUID의 YAML 저장

## 중요: 현재 구현/검증 경계

이 저장소 커밋은 플러그인 소스 및 ItemsAdder 콘텐츠 설정의 첫 구현 단계입니다. 아직 완성 배포본이 아닙니다.

1. 원본 업로드의 5개 `.bbmodel`은 free-format이며 각 파일의 그룹/본과 애니메이션이 0개입니다. ItemsAdder Entity Model로 변환하기 전에 Blockbench에서 본을 구성하고 애니메이션을 제작해야 합니다.
2. ItemsAdder 공식 Blockbench 확장으로 각 모델을 `ItemsAdder Entity Model`로 변환하고 `contents/christmas_pets/` 아래에 저장한 다음 Export 해야 합니다.
3. 모델별 최종 폴더명과 `model_folder` 경로를 확인한 뒤 아래 entity 설정을 확정해야 합니다.
4. Maven 빌드 및 Paper 격리 서버 테스트는 이 커밋만으로 완료된 것이 아닙니다. 운영 서버에 설치하지 마세요.
5. 활성 엔티티가 청크 언로드 상태일 때는 중복 소환을 막기 위해 기존 활성 기록을 유지합니다. 청크가 로드되지 않으면 회수/재소환이 보류됩니다. 다음 단계에서 위치 기반 청크 재탐색을 추가해야 합니다.

## 명령

```text
/펫 목록
/펫 소환 rudolph
/펫 소환 snowman
/펫 소환 penguin
/펫 소환 santa
/펫 소환 nutcracker
/펫 회수
/펫 지급 <온라인플레이어> <종류>   (관리자)
```

펫 종류: `rudolph`, `snowman`, `penguin`, `santa`, `nutcracker`

## 빌드

ItemsAdder 4.0.18 JAR를 기존 저장소의 빌드 방식과 동일하게 로컬 Maven 저장소에 설치합니다.

```sh
mvn install:install-file -Dfile=/path/ItemsAdder_4.0.18.jar -DgroupId=dev.lone -DartifactId=itemsadder -Dversion=4.0.18 -Dpackaging=jar
mvn -f plugins/ChristmasPets/pom.xml package
```

## 다음 구현 단계

- 업로드된 원본 모델의 형상/텍스처를 유지한 리깅 및 애니메이션 제작
- Blockbench 확장 Export 결과물과 entity YAML 확정
- 청크 언로드/월드 이동/재접속 복원 로직 보강
- Maven 컴파일 및 Paper 1.21.11 + ItemsAdder 4.0.18 격리 테스트
- 테스트 통과 후 1.0.0 JAR 및 설치 ZIP 생성

## 0.1.1 model rig repair

A corrected Blockbench source package was prepared as `ChristmasPets_Rigged_Blockbench_v2.zip` in the working session. It repairs the v1 outliner: animation bone UUIDs now resolve to actual bone groups, and every cube is present exactly once in the outliner. Geometry, face UV data and embedded texture sources were preserved in the JSON comparison.

This source ZIP is not yet committed as a binary asset in this repository. The ItemsAdder Entity Model conversion/export still requires desktop Blockbench and the official ItemsAdder extension. See the package README for the conversion steps and limitations. Do not treat it as an exported resource pack.


## 0.2.0 development hardening

- Active pet world/chunk coordinates are now persisted alongside entity UUIDs.
- If Bukkit cannot resolve an active entity UUID because its chunk is unloaded, the plugin loads the recorded chunk and searches for the entity carrying the matching owner PDC tag. This avoids immediately allowing a duplicate pet after restart.
- The current entity chunk is updated when it crosses chunk boundaries; persistence is performed only when the stored world/chunk changes.
- Cross-world follow teleports now calculate a safe destination Y from the destination world's surface.
- Added a one-tick ItemsAdder registry fallback in case the ItemsAdder load event fired before this plugin registered its listener.
- These changes are source-level improvements only. Maven compilation and live Paper/ItemsAdder tests are still pending.

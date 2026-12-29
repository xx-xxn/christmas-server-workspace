# 작업 진행

- WinterVillage 1.2.2 — 보급상자 폭죽·겉날개 추가 및 승인 확률 반영. 격리 서버 검증 통과. 운영 서버 설치 대기.

- WinterNPC 1.4.2 — 집문서 첫 구매 10,000원, 2회차 25,000원 이후 1.5배. Java 21 계산 검증 통과. 운영 서버 설치 대기.

- WinterNPC 1.4.3 — NPC별 시세 활성화와 상점 남은 시간 표시. Java 21 로직 검증 통과, 인게임 표시·결제 검증 대기.

- WinterBoard 1.0.1 — GIF 2MiB 지원. 서버·클라이언트 디코더 및 경계 검사 통과. 운영 서버 화면 검증 대기.

- WinterIdentity 1.0.0 / WinterTPA 1.0.1 / WinterEconomy 1.0.2 — 한글 닉네임과 이번 보급상자 5개. 격리 서버 명령·수령 로직 검증 통과. 입력창·머리 위 표시 및 실제 플레이어 이동·복원 검수 대기.

- 전체 글꼴 — 주아체 선택 확정. 1.21.11용 팩과 기존 아이콘 보존 병합 도구 제작, 구조 검사 통과. 운영 서버 팩 병합·인게임 확인 대기.

- 주아체 운영팩 통합 — 제공받은 그림 리소스팩과 ItemsAdder 팩을 합쳤다. 기존 아이콘 56개와 리소스 보존, ZIP·JSON·이미지·다운로드 검사 통과. 소유자 전용 다운로드에 저장, 인게임 확인 대기. docs/Jua-Server-Pack-Merge-2026-12-14.md 참고.

- 주아체 통합팩 — 사용자 요청으로 로그인 없는 직접 다운로드 추가. 원본 통합 ZIP과 해시 일치.

- WinterVillagerGuard 1.0.0 — 일반 주민 거래·번식 차단. Paper 1.21.11 격리 이벤트 검증 통과, WinterNPC 엔티티 예외 확인. 운영 서버 설치·실플레이 검증 대기.

- 저장소 최신본 정리 — 구버전 배포본·이전 건축 시안 61개 제거, 최종 배포 31개 보존. README·HANDOFF·LATEST.json·사이트 인수인계 갱신, 보존 ZIP/JAR 무결성 검사 통과. 사이트 재제작 대기.

- WinterBoard 1.1.0 — 두 모서리 선택·빈 영역 설치·목록 설정 및 제거 추가. Paper 1.21.11 격리 명령·패킷·저장 검증 통과. 클라이언트 1.0.1 유지. 운영 인게임 렌더링 검증 대기. 구버전 서버 배포본을 최신본으로 교체.

- Christmas Client 1.0.1 — 사용자 최적화 모드 17개 보존 + 상점 1.2.0·전광판 클라이언트 1.0.1을 포함한 1.21.11 MRPACK 생성. ZIP·JSON·원본 일치 검사 통과. 실제 클라이언트 실행 검증 대기.

- WinterIdentity 1.0.1 — 보급 상자 설정 수량 + 귀환권 기본 5장 일괄 지급 추가. 기존 수령 기록 유지. 격리 서버에서 중복 방지·공간 부족·부분 지급·저장 실패 롤백 검증 통과. 실 ItemsAdder 인게임 확인 대기.

- WinterHousingShare 1.0.0 — 소유자의 /집터 초대·추방·멤버 추가. 영문·한글 UUID 연동 및 OP 불필요. 도메인 단위·격리 Paper/WorldGuard 디스크 재로드 검증 통과. 운영 인게임 건축 권한 검증 대기.
- ChristmasPets 0.1.0-SNAPSHOT — Paper 1.21.11 / Java 21 / ItemsAdder 4.0.18 기반 독립 플러그인 골격과 소유권·소환·회수·추종 로직 초안 추가. ItemsAdder 엔티티 모델은 원본 5개 BBModel이 아직 리깅·애니메이션 전이라 미등록 상태. Maven 컴파일·격리 서버·인게임 검증 전이며 배포 금지. feature/christmas-pets 브랜치에서 계속 작업.
- ChristmasPets rigging pass v1 prepared: five source BBModels gain root/body/head/limb bones and `idle`, `walk`, `special` clips. Original geometry/elements and texture arrays were verified unchanged. Archive `ChristmasPets_Rigged_Blockbench_v1.zip` is delivered in the project conversation; binary model archive is not yet committed to GitHub. ItemsAdder Entity Model conversion and visual review remain required; no build or in-game tests performed.
- ChristmasPets 모델 리깅 v2 준비: 5종 BBModel의 Blockbench outliner 본 그룹을 생성하고 애니메이션 본 UUID를 그룹에 연결. 모든 큐브 UUID가 outliner에 정확히 1회 존재하고, 기존 큐브 형상·면 UV·임베디드 텍스처 값이 보존되는지 JSON 검증 완료. 산출물 `ChristmasPets_Rigged_Blockbench_v2.zip`은 작업 세션 파일로 생성했으며 저장소 바이너리에는 아직 미포함. ItemsAdder Entity Model 변환/Export는 공식 데스크톱 Blockbench 확장으로 수행해야 하며 아직 미실행. 운영 배포 금지.
- ItemsAdder 4.0.18 및 ProtocolLib 5.4.0 실제 JAR 검사: plugin.yml 버전과 CustomEntity / ItemsAdderLoadDataEvent API 시그니처 확인. ProtocolLib은 ItemsAdder의 hard dependency이며 ChristmasPets 코드에서 직접 참조하지 않아 직접 Maven 의존성은 제거.
- ChristmasPets 추가 보강: 중복 import 정리, 엔티티 UUID 조회 실패 시 저장된 월드/청크를 탐색하는 복구 경로 수정, 회수/사망 시 애니메이션 상태 정리, 사망 시 바닐라 드롭/경험치 제거.
- Blockbench v2 5종 JSON 정적 검사: 모델별 큐브 11~21개, 그룹 5~7개, idle/walk/special 애니메이션 본 타깃 연결 확인. ItemsAdder 변환 산출물은 아님.
- 빌드 한계: 실행 환경에 Java 21은 있으나 Maven이 없고 외부 Maven 저장소 DNS/네트워크에 접근할 수 없어 Maven 컴파일 및 Paper 런타임 테스트는 아직 수행 불가. ItemsAdder 공식 Blockbench 변환/Export도 데스크톱 Blockbench가 필요.

- Uploaded binary JAR metadata rechecked directly: ItemsAdder 4.0.18 SHA-256 `324eedae38983722d6f2f3677b269af022906c3e13f018677e3f810b7b23fb98`; plugin.yml declares hard dependency ProtocolLib. ProtocolLib JAR version 5.4.0 SHA-256 `ee2e7ab9b5386f2d103081c4d108e61b1035df2ca692b53d6e2409fb1f5caccf`.
- Confirmed ItemsAdder CustomEntity API signatures with javap: spawn(String, Location), byAlreadySpawned(Entity), hasAnimation(String), playAnimation(String), teleport(Location), getEntity(). ItemsAdderLoadDataEvent class exists.
- Build environment check: OpenJDK 21.0.12 present; Maven executable absent; DNS resolution for Maven Central and PaperMC Maven repository fails in this environment. Therefore no Maven compilation or Paper integration test was claimed.

- Official ItemsAdder Entity Model extension v1.3.5 source reviewed. Its conversion path does more than relabel the JSON: it switches to the IA entity bone-rig format, repairs pivots, wraps loose elements, generates unique group names, configures animation mode, and then exports resource models/YAML. Do not fake this by editing `meta.model_format`.
- Re-audited the five supplied Blockbench v2 models: each has one root group with nested bone groups, an embedded 64x64 texture, and `idle` (loop, 2s), `walk` (loop, 1s), `special` (once, 1s). All animator UUIDs point to existing groups. Counts: Rudolph 21 cubes/7 groups; Snowman 14/5; Penguin 11/7; Santa 19/7; Nutcracker 20/7.
- Corrected ItemsAdder content README path to `configs/entities/christmas_pets.yml`, documented the official conversion/export gate, and added `tools/validate_itemsadder_export.py` to check the five entity IDs and exported model folders after GUI export.
- Created local conversion kit v2 with unchanged source projects, entity YAML draft, audit guide, and export validator. No `.iaentitymodel` files, official Export output, or `/iazip` resource pack are present yet.
- Hard limitation: the official extension is a Blockbench desktop plugin and the conversion code depends on the Blockbench runtime/UI. This execution environment has Node but no Blockbench desktop application; therefore the official conversion/export cannot truthfully be marked complete here.

- Re-opened and audited the exact five v2 Blockbench source projects from the conversion kit: all remain `free` format; each has one embedded texture and idle/walk/special clips. Verified all animation animator UUID references resolve to existing outliner groups. Added a dated source audit report at `plugins/ChristmasPets/blockbench/MODEL_AUDIT_2026-12-16.md`.
- Reconfirmed the feature branch contains no `.iaentitymodel` files and no ItemsAdder entity resourcepack model folders for the five pets. Therefore official extension conversion, ItemsAdder Export, `/iazip`, and runtime visual tests remain blocked/not completed.

- Latest plugin source fix: the spawned LivingEntity now sets invulnerability from `settings.protect-from-damage` instead of always forcing invulnerability, so the config switch and damage event listener agree.
- CI run #24 completed successfully on Java 21. Python syntax checks for both export validator scripts passed; Maven clean verify passed; JAR inspection passed (no bundled ItemsAdder API shims); artifact `ChristmasPets-development` uploaded.
- Downloaded and inspected build #24 artifact: JAR contains the main plugin class, plugin.yml and config.yml; ItemsAdder API shim classes are absent. SHA-256: `c9b90a1f9ccf30e9c94fad0ab6b4e7154e9d47c2f6cdda29a7f859ab15c78878`.
- Prepared local development package `ChristmasPets_0.2.2_Build24_Development_Package.zip` with the exact build #24 JAR, five original editable .bbmodel files and ItemsAdder YAML draft.
- Official extension 1.3.5 source was inspected to confirm export destinations: `resourcepack/assets/<namespace>/models/entity/<projectName>/`, with animation `.metadata` in that folder. Updated validator to check these exact artifacts.
- Remaining blocker is unchanged: no official .iaentitymodel projects/exported JSON/metadata exist yet; no /iazip pack or in-game validation can be honestly reported. Blockbench Desktop conversion remains a manual GUI gate.

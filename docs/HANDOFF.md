# 최신 작업 인수인계

최종 배포 파일은 루트 README와 LATEST.json을 기준으로 사용합니다.
기존 배포 환경은 Paper 1.21.11 · Java 21 · ItemsAdder 4.0.18입니다. 신규 26.3 제작 지침에 맞춘 이식은 별도 검증이 필요합니다.

## 설치와 구성

- WinterEconomy 1.0.2를 먼저 설치하고 WinterNPC 1.4.3을 사용합니다.
- WinterIdentity 1.0.0과 WinterTPA 1.0.1은 한글 닉네임 대상 검색에 연동됩니다.
- WinterVillage 1.2.3와 WinterVillage-ItemsAdder-1.2.0.zip을 사용합니다.
- NPC 카드 화면은 WinterShop Client 1.2.0을 설치합니다. 기본 클라이언트는 대화상자를 사용합니다.
- 주택 기능은 WinterHousing-ItemsAdder-1.0.0.zip과 WorldEdit·WorldGuard를 사용합니다.
- 전광판은 WinterBoard 1.1.0 서버 JAR와 WinterBoardClient 1.0.1 및 Fabric API를 함께 사용합니다.
- WinterItemCleanup 1.0.0은 전체 월드 드롭 아이템을 10분마다 정리하고 사전 안내합니다.
- WinterFarming 2.1.7과 WinterFishing 1.3.0 Original Art Full은 각 ZIP의 현행 모델·그림을 기준으로 합니다. 과거 제작 도구를 무작정 재실행하면 현행 그림을 덮을 수 있습니다.

## 상점과 주택

`/상점 선택 <이름>` 후 아이템을 들고 `/상점 등록`을 사용합니다.
가격은 `/상점 수정 <아이템 ID 또는 이름> <구매|판매> <금액>`으로 지정합니다.
2열 × 4행 카드, 수량 선택 구매와 소지 수량 일괄 판매를 지원합니다.
`/상점 변동 켜기` 또는 `/상점 변동 끄기`로 선택한 NPC의 시세를 지정합니다.
카드 UI의 변동 남은 시간은 매초 갱신됩니다.

집문서 첫 구매 10,000원, 두 번째 25,000원, 이후 1.5배입니다. 기존 설정 변경은 [가격 안내](Housing-Price-1.4.2.md)를 확인하세요.
OP가 `/주택구역 월드 <월드 이름>`으로 구매 가능 월드를 지정합니다.
상점에 `winterhousing:land_deed`를 등록합니다. `/주택구역 소유해제`는 현재 청크 소유권을 지우고 구입 횟수를 한 번 차감합니다.

## 이동

마을 귀환권·보호권 도착점은 `/마을 설정 <Multiverse 월드>`으로 공유합니다.
Multiverse-Core 스폰을 사용할 때마다 다시 조회합니다.
`/엔피씨 수정 <이름> 목적지 없음`과 `/마을 해제`로 목적지를 지웁니다.

## 스폰 건축

루트의 winter_spawn_current.zip과 artifacts의 WinterSpawn-New-Village 구성품·인게임 사진을 보존했습니다.
이전 대안 시안은 정리했습니다. 실제 운영 월드 배치 상태는 확인되지 않았습니다.

## 대화에서 정한 상점 기준가

서버에 입력한 실제 가격은 운영 서버의 저장 데이터를 확인해야 합니다. 아래는 대화에서 정리한 1개당 기준가입니다.

- 바닐라 판매가(원): 밀 씨앗 1, 감자 4, 독이 있는 감자 12, 당근 4, 호박씨 1, 수박씨 1, 건초 더미 45, 수박 블록 18, 호박 15. 밀은 건초 더미로 묶어 판매합니다.
- 배추 씨앗 14원, 배추 일반·고급·영웅·전설 판매가 25·40·70·150원.
- 겨울무 씨앗 18원, 겨울무 일반·고급·영웅·전설 판매가 28·45·80·170원.
- 서리열매·오로라열매·빙정근 씨앗은 각 95원, 일반·희귀·영웅·전설·신화 판매가는 각각 65·110·190·420·1,000원.
- 일반 구리 블록의 기준가는 120원입니다. 집문서는 첫 구매 10,000원, 두 번째 25,000원, 이후 1.5배입니다.

## 보급상자 1.2.2

승인한 확률은 황금 당근 39%, 귀환권 25.5%, 보호권 10%, 경험치 병 8%, 수선 책 0.5%, 비행 시간 3 폭죽 15%(5개), 겉날개 2%(1개)입니다. 설치 및 기존 설정 갱신은 plugins/WinterVillage/README.md를 참고합니다. 운영 서버 적용은 별도 진행합니다.

## 집문서 가격 1.4.2

첫 구매 10,000원, 두 번째 25,000원, 이후 1.5배입니다. docs/Housing-Price-1.4.2.md의 기존 서버 설정 교체를 함께 진행하세요.

## NPC별 시세 1.4.3

WinterNPC 1.4.3에서 /상점 선택 후 /상점 변동 켜기·끄기로 시세 대상 NPC를 지정합니다. 미지정 NPC는 고정 가격입니다. 카드 상점 하단에 매초 남은 시간이 표시되며 기본 대화상자는 열었을 때 기준입니다. 설치와 검증은 plugins/WinterNPC/README.md 및 docs/Market-1.4.3.md를 참고하세요.

## 전광판 GIF 용량 1.0.1

GIF 제한을 2MiB로 확대했습니다. artifacts/WinterBoard-1.1.0.zip의 서버 JAR과 클라이언트 모드를 모두 교체하세요. 기존 해상도·프레임·총픽셀 제한은 적용됩니다. 검증은 docs/WinterBoard-1.0.1-verification.md를 참고하세요.

## 한글 닉네임과 이번 첫 보상

WinterIdentity 1.0.0, WinterTPA 1.0.1, WinterEconomy 1.0.2를 함께 설치합니다. 기존 접속자도 한글 닉네임을 등록하면 이번에 겨울 보급 상자 5개를 한 번 받습니다. 닉네임·채팅·Tab·머리 위 표시와 /tpa, /tp, 돈 명령 대상 검색을 연결합니다. 기존 UUID 잔액·주택 데이터는 유지합니다. 설치는 plugins/WinterIdentity/README.md, 검증 한계는 docs/WinterIdentity-1.0.0-verification.md를 참고하세요.

## 서버 글꼴 주아체

사용자가 주아체를 선택했습니다. resource-packs/WinterJuaFont에 소스와 병합 도구가 있습니다. artifacts/WinterJuaFont-1.0.0-Install.zip을 참고하세요. 제공받은 운영팩은 ChristmasVanillaPlus_ItemsAdder_Jua_1.21.11.zip으로 병합·배포했고 사용자가 적용을 확인했습니다. 자세한 내용은 Jua-Server-Pack-Merge-2026-12-14.md를 확인하세요.

## 일반 주민 거래·번식 제한

WinterVillagerGuard 1.0.0을 서버 plugins에 넣고 재시작합니다. 전 월드의 일반 주민만 제한하며 WinterNPC Mannequin 상점은 유지합니다. 설치와 검증 범위는 plugins/WinterVillagerGuard/README.md 및 docs/WinterVillagerGuard-1.0.0-verification.md를 참고하세요.

## 전광판 영역 선택 1.1.0

서버 JAR만 WinterBoard 1.1.0으로 교체합니다. 클라이언트는 WinterBoardClient 1.0.1 유지입니다. /전광판 선택1 → 선택2 → 설치로 두 모서리 직사각형을 등록하고 벽 없이도 표시합니다. /전광판 목록의 설정 버튼 또는 /전광판 설정 <번호>로 조준 없이 설정창을 엽니다. 설치와 검증 범위는 plugins/WinterBoard/README.md 및 docs/WinterBoard-1.1.0-verification.md를 참고하세요.

## 참가자 최적화 접속팩

artifacts/Christmas-Client-1.0.1-MC1.21.11.mrpack을 Modrinth App으로 가져옵니다. 사용자 제공 최적화 모드 17개와 자체 클라이언트 모드 2개를 포함합니다. 설명·재생성 도구는 modpacks/ChristmasClient에 있습니다. 서버 주소·셰이더·서버 Voice Chat 플러그인은 별도입니다. 실제 클라이언트 실행 검증 대기입니다. 사이트 다운로드 링크는 사용자가 직접 설정할 수 있도록 유지했습니다.

## 웰컴 귀환권 추가 1.0.1

WinterIdentity 1.0.1은 기존 상자 수량 설정을 유지하면서 마을 귀환권 기본 5장을 함께 지급합니다. 신규 미수령자 대상이며 기존 수령 기록을 유지합니다. 두 아이템 중 일부만 넣은 경우에도 롤백합니다. 서버 JAR 교체만 필요하고 기존 리소스팩·클라이언트는 유지합니다. 설정 예시는 plugins/WinterIdentity/README.md를 참고하세요.

## 집터 공동 사용

WinterHousingShare 1.0.0 JAR를 plugins에 추가합니다. 기존 WinterNPC는 유지합니다. 본인 청크에서 /집터 초대 <한글 닉네임 또는 영문 계정명>, /집터 추방 <이름>, /집터 멤버를 사용합니다. OP 불필요, 소유자만 관리, 현재 청크만 적용됩니다. WorldGuard 멤버 UUID로 저장하고 WinterIdentity는 한글 연동에 사용합니다. 설명과 검증은 plugins/WinterHousingShare/README.md 및 docs/WinterHousingShare-1.0.0-verification.md를 참고하세요.

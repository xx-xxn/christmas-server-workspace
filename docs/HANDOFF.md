# 이어서 작업할 때

## 현재 상태

- WinterFarming 2.1.6은 나무 화단 연결, 씨앗별 아이콘, 5종 좌클릭 수확, 구별되는 완숙 모델과 등급 별을 포함합니다.
- WinterFishing은 1.3.0 Original Art Full 배포본이 기준입니다. 이 저장소의 ItemsAdder 콘텐츠는 그 ZIP과 맞췄습니다. 구버전 SVG·프로시저럴 제작 도구를 다시 실행하면 현행 그림이 덮일 수 있습니다.
- WinterNPC 1.4.1에는 한글 NPC 명령, 스킨, 정중앙 배치, 3블록 시선 추적과 구매·판매 상점이 있습니다. 목적지가 지정된 이동 NPC는 해당 월드의 Multiverse-Core 스폰으로 이동시킵니다.
- WinterEconomy 1.0.1은 원화, 시작 잔액, 송금, 관리자 지급·차감 및 Bukkit 서비스 인터페이스를 제공합니다.
- ChristmasVanillaPlus 26.3 원본을 1.21.11 리소스팩 형식 75.0으로 변환했습니다. 클라이언트 렌더링은 아직 확인하지 않았습니다.

## 상점 설치 및 검증

1. WinterEconomy 1.0.1과 ItemsAdder 4.0.18을 먼저 설치하고, WinterNPC 1.4.1을 넣습니다.
2. NPC의 기능을 상점으로 지정합니다. `/상점 선택 광물상점`으로 NPC를 선택한 뒤 아이템을 들고 `/상점 등록`을 실행합니다.
3. 실제 아이템 모델이 있는 카드 화면은 [WinterShop Client 팩](../mods/WinterShopClient/README.md)을 설치한 클라이언트에서 엽니다. 기존 클라이언트는 대화상자를 사용합니다.
4. 격리된 Paper 1.21.11에서 WinterEconomy 1.0.1과 ItemsAdder API 대체 구현으로 NPC별 상품 분리, 수량 구매, 일괄 판매 및 잔액 부족 처리를 검증했습니다. 실제 ItemsAdder와 클라이언트에서의 렌더링은 확인이 필요합니다.

공개 소개 사이트는 https://xx-xxn.github.io/christmas-vanilla-plus/ 입니다.

가격은 `/상점 수정 <아이템 ID 또는 이름> <구매|판매> <금액>`으로 설정합니다. 한 페이지에 2열 × 4행을 표시하며 대화상자 버튼으로 거래합니다. 카드마다 구매·판매 가격을 함께 지정할 수 있으며, 설정한 기준가에 시장 배율을 적용합니다. 구매는 수량 선택, 판매는 소지 수량 일괄 처리입니다.

## 이동과 마을 아이템

- [통합 검수 ZIP](../artifacts/Winter-Travel-and-Village-Review.zip)에는 당시의 WinterTPA, WinterNPC, WinterVillage와 마을용 ItemsAdder 아이콘 및 설치 순서가 들어 있습니다.
- 마을 귀환권과 보호권의 도착점은 `/마을 설정 <Multiverse 월드>`으로 공유합니다. 보급 상자 확률과 수량은 WinterVillage 설정에서, 상자 구매가는 NPC 상점에서 관리합니다.
- Paper 1.21.11 테스트에서 요청 버튼과 수신자 구분, NPC 목적지 이동, 귀환권 소모, 사망 보호 이벤트, 상자 공간 부족과 지급 처리를 확인했습니다. 테스트에서는 가상 플레이어와 ItemsAdder 대체 구현을 사용했습니다.

- WinterNPC 1.4.1와 WinterVillage 1.2.1에서는 Multiverse-Core 스폰을 사용할 때마다 다시 조회합니다. `/엔피씨 수정 <이름> 목적지 없음`과 `/마을 해제`로 지정을 지울 수 있습니다.

## 주택 청크

[집문서 팩](../artifacts/WinterHousing-ItemsAdder-1.0.0.zip)을 ItemsAdder에 넣고 [WinterNPC 1.4.1](../artifacts/WinterNPC-1.4.1.jar)을 서버에 설치합니다. 상점 클라이언트는 1.2.0을 사용합니다. 서버의 WorldEdit과 WorldGuard가 필요합니다.
OP가 `/주택구역 월드 <월드 이름>`으로 구매 가능 월드를 지정하고, 상점에 `winterhousing:land_deed`를 등록합니다. 구입가는 플레이어별 25,000원부터 두 배씩 증가합니다. `/주택구역 소유해제`는 현재 청크의 집문서 소유권을 지우고 이전 소유자의 구입 횟수를 한 번 차감합니다.

## 전광판 및 정리 플러그인

- [WinterBoard 설치 ZIP](../artifacts/WinterBoard-1.0.0.zip)의 서버 JAR는 Paper의 `plugins`에 설치합니다. 클라이언트 JAR는 Fabric API와 함께 Fabric 1.21.11의 `mods`에 넣습니다. 격리된 Paper·Fabric 환경에서 최초 접속 시 표시, 벽 등록·제거, 우클릭 설정창, HTTPS GIF 재생·정지를 확인했습니다.
- [WinterItemCleanup 1.0.0](../artifacts/WinterItemCleanup-1.0.0.jar)은 전체 월드의 드롭 아이템을 10분 간격으로 정리합니다. 1분, 30초, 5초 전에 안내합니다.

## 스폰 건축

- 새 마을 작업의 스키매틱은 [마을 10×10청크](../artifacts/WinterSpawn-New-Village-10x10.schem), [트리 광장](../artifacts/WinterSpawn-New-Village-Tree-Plaza.schem), [대장간 정원](../artifacts/WinterSpawn-New-Village-Smith-Garden.schem), [사탕 아치](../artifacts/WinterSpawn-New-Village-Candy-Arch.schem)입니다.
- 다른 시안의 스키매틱과 미리보기는 `artifacts/`에서 원래 파일명으로 찾을 수 있습니다. 운영 서버의 월드와 실제 배치 상태는 이 작업본에서 확인할 수 없습니다.

## 대화에서 정한 상점 기준가

서버에 입력한 실제 가격은 운영 서버의 저장 데이터를 확인해야 합니다. 아래는 대화에서 정리한 1개당 기준가입니다.

- 바닐라 판매가(원): 밀 씨앗 1, 감자 4, 독이 있는 감자 12, 당근 4, 호박씨 1, 수박씨 1, 건초 더미 45, 수박 블록 18, 호박 15. 밀은 건초 더미로 묶어 판매합니다.
- 배추 씨앗 14원, 배추 일반·고급·영웅·전설 판매가 25·40·70·150원.
- 겨울무 씨앗 18원, 겨울무 일반·고급·영웅·전설 판매가 28·45·80·170원.
- 서리열매·오로라열매·빙정근 씨앗은 각 95원, 일반·희귀·영웅·전설·신화 판매가는 각각 65·110·190·420·1,000원.
- 일반 구리 블록의 기준가는 120원입니다. 플레이어별 집문서 첫 구매가는 25,000원이며 기본 배율은 2입니다.

## 보급상자 1.2.2

승인한 확률은 황금 당근 39%, 귀환권 25.5%, 보호권 10%, 경험치 병 8%, 수선 책 0.5%, 비행 시간 3 폭죽 15%(5개), 겉날개 2%(1개)입니다. 설치 및 기존 설정 갱신은 plugins/WinterVillage/README.md를 참고합니다. 운영 서버 적용은 별도 진행합니다.

## 집문서 가격 1.4.2

첫 구매 10,000원, 두 번째 25,000원, 이후 1.5배입니다. docs/Housing-Price-1.4.2.md의 기존 서버 설정 교체를 함께 진행하세요.

## NPC별 시세 1.4.3

WinterNPC 1.4.3에서 /상점 선택 후 /상점 변동 켜기·끄기로 시세 대상 NPC를 지정합니다. 미지정 NPC는 고정 가격입니다. 카드 상점 하단에 매초 남은 시간이 표시되며 기본 대화상자는 열었을 때 기준입니다. 설치와 검증은 plugins/WinterNPC/README.md 및 docs/Market-1.4.3.md를 참고하세요.

## 전광판 GIF 용량 1.0.1

GIF 제한을 2MiB로 확대했습니다. artifacts/WinterBoard-1.0.1.zip의 서버 JAR과 클라이언트 모드를 모두 교체하세요. 기존 해상도·프레임·총픽셀 제한은 적용됩니다. 검증은 docs/WinterBoard-1.0.1-verification.md를 참고하세요.

## 한글 닉네임과 이번 첫 보상

WinterIdentity 1.0.0, WinterTPA 1.0.1, WinterEconomy 1.0.2를 함께 설치합니다. 기존 접속자도 한글 닉네임을 등록하면 이번에 겨울 보급 상자 5개를 한 번 받습니다. 닉네임·채팅·Tab·머리 위 표시와 /tpa, /tp, 돈 명령 대상 검색을 연결합니다. 기존 UUID 잔액·주택 데이터는 유지합니다. 설치는 plugins/WinterIdentity/README.md, 검증 한계는 docs/WinterIdentity-1.0.0-verification.md를 참고하세요.

## 서버 글꼴 주아체

사용자가 주아체를 선택했습니다. resource-packs/WinterJuaFont에 소스와 병합 도구가 있습니다. artifacts/WinterJuaFont-1.0.0-Install.zip을 참고하세요. 현재 운영 서버의 최종 배포 ZIP을 받아 병합하는 단계와 인게임 검증이 남아 있습니다.

## 일반 주민 거래·번식 제한

WinterVillagerGuard 1.0.0을 서버 plugins에 넣고 재시작합니다. 전 월드의 일반 주민만 제한하며 WinterNPC Mannequin 상점은 유지합니다. 설치와 검증 범위는 plugins/WinterVillagerGuard/README.md 및 docs/WinterVillagerGuard-1.0.0-verification.md를 참고하세요.

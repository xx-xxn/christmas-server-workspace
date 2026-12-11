# 이어서 작업할 때

## 현재 상태

- WinterFarming 2.1.6은 나무 화단 연결, 씨앗별 아이콘, 5종 좌클릭 수확, 구별되는 완숙 모델과 등급 별을 포함합니다.
- WinterFishing은 1.3.0 Original Art Full 배포본이 기준입니다. 이 저장소의 ItemsAdder 콘텐츠는 그 ZIP과 맞췄습니다. 구버전 SVG·프로시저럴 제작 도구를 다시 실행하면 현행 그림이 덮일 수 있습니다.
- WinterNPC 1.1.2에는 한글 NPC 명령, 스킨, 정중앙 배치, 3블록 시선 추적과 구매·판매 상점이 있습니다. 야생 이동은 저장된 기능 구분만 있습니다.
- WinterEconomy 1.0.1은 원화, 시작 잔액, 송금, 관리자 지급·차감 및 Bukkit 서비스 인터페이스를 제공합니다.
- ChristmasVanillaPlus 26.3 원본을 1.21.11 리소스팩 형식 75.0으로 변환했습니다. 클라이언트 렌더링은 아직 확인하지 않았습니다.

## 상점 설치 및 검증

1. WinterEconomy 1.0.1과 ItemsAdder 4.0.18을 먼저 설치하고, WinterNPC 1.1.2을 넣습니다.
2. NPC의 기능을 상점으로 지정합니다. `/상점 선택 광물상점`으로 NPC를 선택한 뒤 아이템을 들고 `/상점 등록`을 실행합니다.
3. 카드 인터페이스는 ZIP에 포함된 별도 리소스팩을 적용합니다. 서버 배포 방법은 [WinterNPC 설치 안내](../plugins/WinterNPC/README.md)를 확인하세요.
4. 격리된 Paper 1.21.11에서 WinterEconomy 1.0.1과 ItemsAdder API 대체 구현으로 NPC별 상품 분리, 수량 구매, 일괄 판매 및 잔액 부족 처리를 검증했습니다. 실제 ItemsAdder와 클라이언트에서의 렌더링은 확인이 필요합니다.

공개 소개 사이트는 https://xx-xxn.github.io/christmas-vanilla-plus/ 입니다.

가격은 `/상점 수정 <아이템 ID 또는 이름> <구매|판매> <금액>`으로 설정합니다. 카드당 거래 방향은 하나입니다. 구매는 수량 선택, 판매는 소지 수량 일괄 처리입니다.

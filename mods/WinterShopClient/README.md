# WinterShop Client

Minecraft Java 1.21.11, Java 21, Fabric Loader 0.18.4 및 Fabric API가 필요합니다.
Modrinth App에서 `WinterShop-Client-1.2.3.mrpack`을 가져오면 필요한 클라이언트 구성이 설치됩니다.

서버에는 Paper용 `WinterNPC-1.4.5.jar`를 설치합니다. 기존 WinterEconomy와 ItemsAdder 및 배포 중인 아이템 리소스팩은 계속 사용합니다.
NPC 상점 명령과 기존 상품 목록은 그대로 사용할 수 있습니다.

- 상품 이미지는 서버가 전달한 아이템으로 렌더링합니다. ItemsAdder 모델은 해당 서버 리소스팩을 수락한 뒤 표시됩니다.
- 판매 버튼은 현재 소지한 동일 상품을 전량 판매합니다. 구매 버튼은 수량 선택 화면을 엽니다.
- 플러그인은 현재 화면 토큰, NPC 거리, 상품, 수량, 가격 및 잔액을 거래 시점에 확인합니다.
- 클라이언트 모드 없이 접속하면 기본 대화상자가 열립니다. 기존 카드 팩을 사용하지 않을 경우 WinterNPC의 `shop.card-resource-pack`을 `false`로 설정합니다.

Gradle 9.2.1과 Java 21로 이 폴더에서 `gradle build`를 실행하면 배포용 모드 JAR을 생성할 수 있습니다.

시세가 변동된 구매·판매 상품에는 상품 이름 아래에 기준가가 표시됩니다. 카드에서 기준가를 보려면 WinterNPC 1.4.5와 WinterShopClient 1.2.3를 사용하세요. 거래에는 현재가가 적용됩니다.

WinterNPC 1.4.7의 구매 한도와 남은 수량을 구매 화면에 표시합니다.

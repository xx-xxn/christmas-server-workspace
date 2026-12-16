# Christmas Client 1.0.2

Minecraft Java 1.21.11 / Fabric Loader 0.20.1 / Java 21 접속팩입니다.
사용자가 제공한 최적화 모드 17개를 유지하고 WinterShopClient 1.2.1과 WinterBoardClient 1.0.1을 추가했습니다.

## 설치

artifacts/Christmas-Client-1.0.2-MC1.21.11.mrpack을 다운로드하고 Modrinth App에서 가져오기로 설치하세요.
이 파일은 서버 plugins에 넣는 파일이 아닙니다. 참가자 각자의 클라이언트에 설치합니다.
외부 모드 17개는 설치할 때 Modrinth CDN에서 내려받고, 자체 제작 클라이언트 2개는 팩 overrides/mods에 포함합니다.
총 최상위 모드 JAR는 19개입니다. 내부 모듈 수는 게임의 모드 목록에서 더 크게 표시될 수 있습니다.

서버 주소는 아직 포함하지 않았습니다. 게임 실행 후 멀티플레이에서 운영자의 주소를 추가하세요.
서버 리소스팩을 허용해 커스텀 아이템을 표시하세요.

음성 채팅은 Paper 서버의 Simple Voice Chat 플러그인 및 UDP 포트 설정이 추가로 필요합니다.
Iris용 셰이더 파일과 개인 설정은 포함하지 않았습니다.

## 검증 범위

원본의 17개 모드 다운로드 목록·해시·파일 크기와 Fabric/Minecraft 의존성은 그대로입니다.
별도 점검에서 원본 17개 JAR의 SHA-1·SHA-512·ZIP 및 필수 의존 ID를 확인했습니다.
추가한 두 자체 모드는 Minecraft 1.21.11 / Java 21 / Fabric Loader >=0.18.4를 요구하므로 팩의 0.20.1과 선언 조건이 맞습니다.
MRPACK ZIP·JSON·추가 JAR 원본 일치를 확인했습니다.
실제 Modrinth App 가져오기, 클라이언트 부팅 및 운영 서버의 상점·전광판·음성 채팅은 설치 후 확인해야 합니다.

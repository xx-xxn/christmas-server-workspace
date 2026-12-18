# 주아체 운영 리소스팩 통합

사용자가 올린 ChristmasVanillaPlus_InfinitePaintings.zip과 generated.zip에 승인된 주아체를 통합했다. Minecraft Java 1.21.11용이다.

- 최종 파일 5,627개, 기존 ItemsAdder 아이콘 폰트 제공자 56개 보존.
- 중복 리소스 내용 충돌은 pack.mcmeta만 있었으며 ItemsAdder 오버레이 메타데이터를 유지했다.
- ItemsAdder ZIP 보호용 헤더는 실제 데이터 디스크립터와 비교해 모두 검증하고 표준 ZIP으로 재작성했다.
- 보호 PNG 원본 바이트는 보존했다. 픽셀 해석 검증은 메모리 사본의 CRC 및 Adler 체크섬을 정규화해서 수행했다.
- 기존 그림·모델·텍스처는 폰트와 팩 설명 외에는 바이트 단위로 유지됐다.
- 통합 ZIP 다운로드 및 무결성 검증 통과. 실제 인게임 표시는 확인 대기다.

사용자 요청에 따라 로그인 없는 직접 다운로드를 추가했다.

https://github.com/xx-xxn/christmas-server-workspace/raw/refs/heads/main/artifacts/ChristmasVanillaPlus_ItemsAdder_Jua_1.21.11.zip

파일명 ChristmasVanillaPlus_ItemsAdder_Jua_1.21.11.zip

## 감자·당근 박스 업데이트

기존 공개 다운로드 주소의 ZIP에 감자 박스와 당근 박스 모델을 추가했습니다. 서버가 이 주소에서 직접 팩을 불러오면 재접속 후 새 팩을 받아 확인하세요.

같은 주소에서 예전 파일이 캐시되거나 다른 호스트에서 직접 ZIP을 배포하는 경우, 아래 버전별 ZIP을 사용합니다. 서버에서 이미 구성한 팩 배포 방식에 따라 다운로드 주소나 배포 ZIP을 교체하면 됩니다. SHA-1을 입력하지 않는 설정에서는 별도 SHA-1 입력 없이 적용합니다.

https://raw.githubusercontent.com/xx-xxn/christmas-server-workspace/4b7edc0/artifacts/ChristmasVanillaPlus_ItemsAdder_Jua_1.21.11-Produce-Boxes.zip

## 겨울 룰렛 업데이트

감자·당근 박스가 포함된 통합팩에 `assets/winterroulette`를 추가했습니다. 기존 파일과 `pack.mcmeta`를 보존했습니다.

`server.properties`의 `resource-pack=`으로 통합팩을 이미 배포한다면 같은 팩을 사용합니다. 이 구성에서 룰렛 전용 ItemsAdder 병합 경로와 `iazip`은 필요 없습니다. 서버 접속 시 팩을 보내는 쪽은 기존 배포 설정에 맞춰 하나로 운영합니다. 호스트 주소가 고정된 커밋을 가리키거나 다른 호스트에 업로드한 경우 최신 ZIP으로 주소 또는 파일을 교체합니다.

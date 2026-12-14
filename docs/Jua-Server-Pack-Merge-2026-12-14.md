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

SHA-1 6fac541359f1d033b15784369157d6313863f6dd

SHA-256 f4be37ceaca3f545d3c2cffcc0d700ebe20396bd8cb8a9abb4db813a983bb050

/iazip으로 새 팩을 생성하면 다시 주아체를 병합해야 한다. 배포 URL과 SHA-1 변경은 실제 호스팅 방식에 맞춰 진행한다.

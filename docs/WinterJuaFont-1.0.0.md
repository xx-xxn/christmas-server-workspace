# 주아체 리소스팩 검증

- 원본 TTF에서 기본 한글 2,367자와 시안 문장의 문자 지원, OFL 배포 라이선스를 확인했다.
- Minecraft TTF 로더가 font/ 경로를 붙이는 것을 확인하고 winterfont:jua.ttf를 assets/winterfont/font/jua.ttf에 연결했다.
- 리소스팩 형식 75, PNG 생성 없이 기존 시안 승인 폰트만 포함했다.
- 병합 검사에서 기존 ItemsAdder 형식 bitmap provider, 다른 네임스페이스 파일과 pack.mcmeta의 바이트 보존을 확인했다. 반복 병합 시 주아체 provider 중복이 없고 입력·출력 중복이나 파일 충돌을 거부한다.
- Minecraft 1.21.11의 실제 화면 및 현재 운영 서버의 최종 ItemsAdder ZIP 병합은 미검증이다.

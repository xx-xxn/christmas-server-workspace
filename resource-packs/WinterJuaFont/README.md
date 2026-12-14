# 겨울 서버 전체 글꼴 · 주아체 1.0.0

현재 운영 프로젝트 환경인 Minecraft Java 1.21.11용입니다. Google Fonts에서 받은 Jua-Regular.ttf를 원본 그대로 사용하며 SIL Open Font License를 함께 배포합니다. 주아체가 포함하지 않은 글자는 기본 폰트 제공자로 넘어갑니다.

## 먼저 보기

WinterJuaFont-1.0.0-MC1.21.11.zip을 압축 상태로 클라이언트 resourcepacks에 넣고 활성화합니다. 현재 서버팩보다 위에 놓아 로컬 테스트할 수 있습니다. 이 단독 팩은 기본 폰트 provider를 바꾸므로 서버 ItemsAdder 아이콘은 최종 병합본에서 확인합니다. 실제 전체 적용 전 현재 서버 팩으로 병합하세요.

## 운영 서버 팩에 병합

서버가 현재 배포하는 완성된 ZIP과 이 글꼴 ZIP을 준비합니다. Python 3에서 아래를 실행하면 기존 기본 폰트 providers 앞에 주아체를 추가하고 기존 아이콘·폰트·텍스처·메타데이터를 보존합니다.

```sh
python merge.py 현재서버팩.zip WinterJuaFont-1.0.0-MC1.21.11.zip 서버팩-주아체.zip
```

입력 ZIP과 다른 새 출력 파일명을 지정합니다. 병합된 ZIP을 기존 리소스팩 배포 위치에 올리고 그 서비스가 사용하는 URL·SHA-1을 갱신한 뒤 재접속해 적용합니다. ItemsAdder로 팩을 다시 생성했다면 새 최종 ZIP에도 다시 병합해야 합니다. 생성된 최종 ZIP 파일을 제공하면 이 병합 작업을 대신 진행할 수 있습니다.

채팅·아이템 설명·일반 메뉴처럼 minecraft:default를 사용하는 글자가 주아체로 표시됩니다. UI가 별도 폰트를 명시한 부분과 아이콘 전용 폰트는 기존 제공자를 사용합니다.

원본 https://github.com/google/fonts/tree/main/ofl/jua

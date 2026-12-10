# WinterFishing 1.3.0

대상 서버는 Paper 1.21.11, Java 21, ItemsAdder 4.0.18입니다. WinterFishing은 모든 월드에서 같은 모델과 어획 규칙을 사용합니다.

## 설치

1. Paper 서버를 종료하고, 기존 WinterFishing JAR이 있으면 백업해 둡니다. `WinterFishing-1.3.0.jar`를 서버의 `plugins/`에 넣습니다.
2. `itemsadder/contents/winterfishing/` 폴더를 서버의 `plugins/ItemsAdder/contents/` 아래에 복사합니다.
3. ItemsAdder와 대상 버전에 맞는 ProtocolLib을 설치하고 서버를 시작합니다. 기존에 ItemsAdder가 정상 작동하는 서버에서는 같은 ProtocolLib 구성을 사용합니다.
4. 콘솔에서 `iazip`을 실행해 ItemsAdder 팩을 생성합니다. 접속 중인 클라이언트에서 새 리소스팩을 적용한 후 아래 절차를 확인합니다.
5. 콘솔에 `WinterFishing ready in all worlds (18 ItemsAdder item IDs).`가 표시되면 낚시용 아이템 등록이 완료된 것입니다.

## 동작 확인

- `/winterfish give frost_rod`로 서리 낚싯대를 받아 투척과 회수 때 모델이 전환되는지 확인합니다.
- `/winterfish give glacier_dragonfish`로 빙하룡어를 받아 인벤토리와 손에 든 외형을 확인합니다. `/winterfish list`에서 전체 ID를 확인할 수 있습니다.
- 같은 낚싯대와 어획물을 들고 겨울 스폰과 야생을 오가며 외형이 동일한지 확인합니다.
- 낚시에서 대구·연어·복어가 나올 때만 겨울 어획 추첨이 적용됩니다. 겨울 어획 추첨 확률은 일반 낚싯대 24%, 서리 낚싯대 100%입니다. 나머지 경우는 명태·북극곤들매기·자주복으로 표시됩니다. 열대어·보물·쓰레기의 처리는 바닐라를 따릅니다.
- 서리 낚싯대를 반대 손에 들고 일반 낚싯대로 던졌다면 일반 낚싯대 확률이 적용됩니다. 반대 조건도 시험할 수 있습니다.
- 조합법은 기존과 동일합니다. 위 줄은 `빈칸 / 푸른 얼음 / 막대기`, 가운데 줄은 `푸른 얼음 / 막대기 / 실`, 아래 줄은 `막대기 / 빈칸 / 실`입니다.

기존 26.3 JAR에서 제작한 서리 낚싯대는 고유 태그로 식별됩니다. 기존 어획물과 낚싯대의 모델 키는 기존 통합팩을 참조하므로, 새 외형을 확인할 때는 새 버전에서 지급하거나 제작한 아이템을 사용하세요.

## 소스 빌드

Java 21과 Maven이 필요합니다. 첨부 ItemsAdder JAR을 로컬 Maven 저장소에 등록합니다.

```sh
mvn install:install-file -Dfile=/path/ItemsAdder_4.0.18.jar \
  -DgroupId=dev.lone -DartifactId=itemsadder -Dversion=4.0.18 -Dpackaging=jar
mvn package
```

기존 1.2.6 리소스팩에서 다시 에셋을 추출하려면 아래 명령을 사용합니다.

```sh
python3 tools/build-content.py /path/ChristmasVanillaPlus-WinterFishing-1.2.6-HeldModelFix.zip itemsadder/contents/winterfishing
python3 tools/draw-fish.py
```

## 1.3.0 외형 및 탭 자동완성

17종 모두 전용 32×32 투명 PNG를 사용합니다. 명태·북극곤들매기·자주복은 1.2.0부터 지급하거나 낚은 아이템에 전용 외형이 적용됩니다. 1.2.0 아이템은 같은 ItemsAdder ID를 사용하므로 팩을 다시 적용하면 외형이 갱신됩니다. 낚싯대 모델, 어종별 분류, 어획 확률, 조합법은 1.1.0의 값을 사용합니다.

`WinterFishing-1.3.0-texture-preview.png`는 실제 텍스처 17장을 확대해 정리한 이미지입니다. 인벤토리, 손, 바닥에서 동일한 아이템 텍스처를 사용합니다.

탭 자동완성 예시입니다.

- `/winterfish <Tab>`은 `list`를, 관리자에게는 `give`와 `reload`도 제안합니다.
- `/winterfish give pu<Tab>`은 `puffer`를 제안합니다.
- `/winterfish give puffer <Tab>`은 명령 실행자에게 보이는 접속 플레이어 이름을 제안합니다.

## 검증 범위

Java 21 및 Paper 1.21.11 API로 컴파일했고, 아이템 ID 18개, 모델 참조, 17장 PNG의 크기·투명도, 1.1.0 대비 어종·등급·확률, 낚싯대 파일의 일치 여부를 검사했습니다. Paper 격리 서버에서 관리자 및 일반 사용자 명령 제안, 대소문자 무관 아이템 접두사 검색, 전체 18개 아이템 ID를 검증했습니다. 접속자가 있는 경우의 이름 제안과 1.3.0 팩의 실제 인게임 외형은 운영 서버에서 확인해야 합니다.

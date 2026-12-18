# WinterRoulette 1.0.0

Paper 1.21.11 · Java 21

1. 서버를 종료하고 기존 WinterEconomy JAR를 꺼낸 뒤 동봉한 `WinterEconomy-1.0.3.jar`와 `WinterRoulette-1.0.0.jar`를 `plugins`에 넣습니다. 기존 이코노미 데이터 폴더를 그대로 사용합니다.
2. ZIP의 `ItemsAdder-pack/assets`를 서버의 `plugins/WinterRoulette/resource pack/assets`에 복사합니다.
3. ItemsAdder 설정의 기존 `merge_other_plugins_resourcepacks_folders` 목록에 `- WinterRoulette/resource pack`을 추가합니다. 서버를 시작한 뒤 `/iazip`으로 리소스팩을 갱신합니다.

## 설치와 플레이

- OP가 위 두 칸이 빈 받침 블록을 바라보고 `/룰렛 설치 발급기` 또는 `/룰렛 설치 기계`를 입력합니다. 기계는 설치한 플레이어를 향합니다.
- 제거할 기계를 바라보고 `/룰렛 제거`를 입력합니다.
- 발급기를 우클릭하고 금액을 입력해 눈꽃 토큰을 받습니다. 토큰은 발급 계정에 귀속됩니다.
- 눈꽃 토큰을 주 손에 들고 룰렛 기계를 우클릭합니다. 색을 고르고 회전을 누르면 정산 뒤 기계 정면에서 바퀴가 돌아갑니다. 한 기기와 한 플레이어는 각각 동시에 한 판만 진행할 수 있습니다.
- `/룰렛 결과`로 최근 결과를 확인합니다. 인벤토리에서 잃어버린 미사용 토큰은 `/룰렛 토큰복구`로 복구할 수 있습니다. 동일 토큰 ID는 한 번만 정산됩니다.
- `plugins/WinterRoulette/config.yml`에서 발급 최소·최대 금액 및 보유 가능한 미사용 토큰 한도를 설정합니다. 기본 100~1,000,000원, 최대 64장입니다. 서버 재시작 후 적용됩니다.

| 색상 | 37칸 중 | 지급 배수 |
| --- | ---: | ---: |
| 빨강 | 18 | 2배 |
| 검정 | 18 | 2배 |
| 금색 | 1 | 36배 |

토큰 발급과 잔액 차감, 토큰 사용과 당첨금 지급은 각각 WinterEconomy 잔액 파일에 한 번에 저장됩니다.

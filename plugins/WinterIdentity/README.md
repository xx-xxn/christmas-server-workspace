# WinterIdentity 1.0.1

Paper 1.21.11 · Java 21 · ItemsAdder 4.0.18

## 설치

서버를 종료하고 설치 ZIP의 WinterIdentity-1.0.1.jar, WinterTPA-1.0.1.jar, WinterEconomy-1.0.2.jar를 plugins에 넣습니다. 기존 WinterTPA 및 WinterEconomy JAR은 새 버전으로 교체합니다. 기존 데이터 폴더와 잔액, NPC, 집문서 데이터는 유지합니다. 실제 보상 아이템을 위해 기존 WinterVillage ItemsAdder 팩이 로드되어 있어야 합니다.

서버를 시작하면 기존 참가자를 포함해 닉네임을 아직 등록하지 않은 사람에게 입력창을 표시합니다. 한글을 포함한 2~12자이며 숫자·영문·밑줄을 함께 쓸 수 있습니다. 공백과 특수문자는 제외합니다. 기존 참가자도 이번에 등록하면 설정한 수량의 겨울 보급 상자와 마을 귀환권 5장을 한 번 받습니다. 별도의 클라이언트 모드는 필요하지 않습니다.

## 명령

- /닉네임 — 등록창 또는 현재 닉네임 확인.
- /닉네임 눈사람 — 직접 등록. 등록 완료 후에는 재등록이 제한됩니다.
- /보급수령 — 공간 부족이나 아이템 준비 지연으로 미수령한 보상 수령.
- /tpa 눈사람 — 이동 요청. 기존 /수락, /거절을 사용합니다.
- /돈 송금 눈사람 1000 — 같은 UUID 계좌로 송금합니다. 오프라인 등록자도 계좌가 있으면 대상이 됩니다.
- /돈 지급 눈사람 1000, /돈 차감 눈사람 1000 — 기존 관리자 권한이 필요합니다.
- /tp 눈사람 또는 /tp 눈사람 다른사람 — 기존 minecraft.command.teleport 권한으로 이동합니다. 계정명·좌표·선택자도 기본 명령에 전달합니다. /minecraft:tp를 직접 실행하면 바닐라의 계정명 규칙을 사용합니다.

닉네임은 채팅, 접속자 목록, 접속·퇴장 메시지와 머리 위에 표시됩니다. 머리 위 표시는 바닐라 이름표를 숨기고 TextDisplay를 플레이어 높이에 맞춰 이동시키는 방식입니다. 몸을 숨기거나 웅크리거나 관전 중이면 해당 표시도 숨깁니다. 본인에게는 자신의 표시를 보내지 않습니다. 기존 스코어보드에 시야 제어만 추가하고 비활성화 시 원래 상태로 복원합니다. 다른 이름표·스코어보드 플러그인과 실제 화면의 호환은 운영 전 확인하세요.

## 데이터

닉네임 매핑은 plugins/WinterIdentity/nicknames.yml에 UUID별로 저장됩니다. 접속 계정명과 UUID는 그대로 사용합니다. 보상 기록은 해당 플레이어 .dat의 winteridentity:welcome_received_v1 표시로 보관하며 아이템 인벤토리와 함께 저장됩니다. 재접속·닉네임 파일 변경만으로 재지급되지 않습니다. 플레이어 데이터 백업을 함께 보존하세요.

보상이 들어갈 공간이 부족하면 상자를 바닥에 떨어뜨리지 않고 미수령 상태로 보관하며, 공간을 확보하면 자동 재시도 또는 /보급수령으로 받을 수 있습니다. 서버의 첫 보상 설정은 plugins/WinterIdentity/config.yml에서 아이템 ID와 수량을 수정합니다. 변경은 아직 받지 않은 사람에게 적용됩니다.

## 빌드

각 프로젝트의 pom.xml로 Java 21 Maven 빌드합니다. WinterIdentity는 사용 권한이 있는 ItemsAdder 4.0.18 JAR을 Maven 로컬 저장소에 등록해야 합니다. WinterTPA와 WinterEconomy는 WinterIdentity를 선택 의존성으로 사용하며, 꺼져 있을 때는 기존 계정명을 사용합니다.

## 1.0.1 보상 설정

기존 사용자는 서버 종료 후 WinterIdentity JAR만 1.0.1로 교체합니다. WinterTPA·WinterEconomy는 기존 최신 버전을 유지합니다.
기존 config.yml의 welcome-reward.item과 count를 유지합니다. 새 항목이 없으면 마을 귀환권 5장이 기본으로 추가됩니다.
원하는 경우 welcome-reward 바로 아래에 return-scroll을 추가할 수 있습니다.

```yaml
welcome-reward:
  item: wintervillage:supply_crate
  count: 5
  return-scroll:
    item: wintervillage:return_scroll
    count: 5
```

예시의 첫 count는 보급 상자 수량입니다. 기존에 10개 등으로 변경했다면 그 값을 유지하세요. 두 수량은 각각 1~64를 지원합니다.
아이템 둘 중 하나가 준비되지 않거나 공간이 부족하면 둘 다 지급하지 않고 다시 받을 수 있도록 유지합니다.
저장 실패 시에도 인벤토리와 수령 표시를 되돌립니다. 이미 보상을 받은 사람은 추가 지급하지 않습니다.
보상 지급 기록이나 nicknames.yml, 월드 playerdata를 삭제할 필요가 없습니다. 리소스팩 재생성도 필요하지 않습니다.
귀환권 사용 목적지는 기존 WinterVillage의 /마을 설정에서 지정한 마을입니다.

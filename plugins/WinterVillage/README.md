# WinterVillage 1.2.2

Paper 1.21.11에서 `WinterVillage-1.2.2.jar`를 `plugins`에 설치합니다.
`WinterVillage-ItemsAdder-1.2.0.zip`을 `plugins/ItemsAdder`에 풉니다. 최종 설정 파일 경로는 `plugins/ItemsAdder/contents/wintervillage/configs/wintervillage.yml`입니다.
서버를 재시작하고 `/iazip`을 실행합니다.

1. Multiverse-Core에서 마을 월드의 스폰을 지정한 뒤 `/마을 설정 winter_spawn`을 실행합니다. 월드 이름은 서버에 맞게 바꾸세요. 이후 Multiverse에서 스폰을 변경하면 귀환과 보호권 부활에도 반영됩니다. `/마을 해제`로 지정을 제거합니다.
2. `/iaget wintervillage:return_scroll`로 귀환권을 받아 주 손에 들고 우클릭합니다. 이동 성공 시 1장을 사용합니다.
3. `/iaget wintervillage:protection_scroll`로 보호권을 얻습니다. 사망 시 1장을 사용해 아이템과 경험치를 보존하고 마을에 부활합니다.
4. `/iaget wintervillage:supply_crate`로 상자를 얻고 주 손에 든 채 NPC 상점에 등록합니다.

```text
/상점 선택 <보급 상인 이름>
/상점 등록
/상점 수정 wintervillage:supply_crate 구매 <가격>
```

상자를 주 손에 들고 우클릭하면 황금 당근 4개(39%), 귀환권 1장(25.5%), 보호권 1장(10%), 경험치 병 3개(8%), 수선 책 1권(0.5%), 비행 시간 3 폭죽 5개(15%), 겉날개 1개(2%) 중 하나가 나옵니다.
상자는 보상이 지급될 때 1개 소모됩니다. 모든 가능한 보상에 대한 공간이 필요합니다.
`plugins/WinterVillage/config.yml`의 `rewards`에서 확률과 수량을 바꾸고 서버를 재시작하세요. 확률 합계는 100이어야 합니다.

1.0.0과 1.1.0은 제작 단계별 보관본입니다. 설치할 때는 최신 JAR 1.2.2과 ItemsAdder 팩 1.2.0을 사용합니다.

기본 확률표 갱신과 사용자 설정 보존은 아래 1.2.2 갱신 절차를 참고하세요.

## 1.2.2 보급상자 갱신

서버를 종료하고 기존 WinterVillage JAR을 1.2.2로 교체한 뒤 시작합니다. ItemsAdder 팩은 1.2.0을 사용합니다. 이전 기본 확률표(60/30/10 또는 54/25.5/10/10/0.5)는 새 확률표로 자동 전환합니다. 기존 수량과 마을 스폰은 유지합니다. 직접 수정한 확률표에는 새 보상을 0%로 추가하므로 config.yml의 rewards를 아래 예시로 수정하고 재시작합니다.

```yaml
rewards:
  golden-carrot:
    chance: 39
    count: 4
  return-scroll:
    chance: 25.5
    count: 1
  protection-scroll:
    chance: 10
    count: 1
  experience-bottle:
    chance: 8
    count: 3
  mending-book:
    chance: 0.5
    count: 1
  firework-rocket:
    chance: 15
    count: 5
    # 폭죽 별 없는 비행용 로켓의 비행 시간 (1~3)
    flight-duration: 3
  elytra:
    chance: 2
    count: 1
```

chance는 확률, count는 수량입니다. 합계는 100이며 firework-rocket.flight-duration은 1~3입니다. 폭죽 별이 없는 비행용 로켓을 지급합니다.

# WinterVillage 1.2.0

Paper 1.21.11에서 `WinterVillage-1.2.0.jar`를 `plugins`에 설치합니다.
`WinterVillage-ItemsAdder-1.2.0.zip`을 `plugins/ItemsAdder`에 풉니다. 최종 설정 파일 경로는 `plugins/ItemsAdder/contents/wintervillage/configs/wintervillage.yml`입니다.
서버를 재시작하고 `/iazip`을 실행합니다.

1. 관리자가 마을 귀환 지점에 서서 `/마을 설정`을 실행합니다.
2. `/iaget wintervillage:return_scroll`로 귀환권을 받아 주 손에 들고 우클릭합니다. 이동 성공 시 1장을 사용합니다.
3. `/iaget wintervillage:protection_scroll`로 보호권을 얻습니다. 사망 시 1장을 사용해 아이템과 경험치를 보존하고 마을에 부활합니다.
4. `/iaget wintervillage:supply_crate`로 상자를 얻고 주 손에 든 채 NPC 상점에 등록합니다.

```text
/상점 선택 <보급 상인 이름>
/상점 등록
/상점 수정 wintervillage:supply_crate 구매 <가격>
```

상자를 주 손에 들고 우클릭하면 황금 당근 4개(60%), 귀환권 1장(30%), 보호권 1장(10%) 중 하나가 나옵니다.
상자는 보상이 지급될 때 1개 소모됩니다. 모든 가능한 보상에 대한 공간이 필요합니다.
`plugins/WinterVillage/config.yml`의 `rewards`에서 확률과 수량을 바꾸고 서버를 재시작하세요. 확률 합계는 100이어야 합니다.

1.0.0과 1.1.0은 제작 단계별 보관본입니다. 설치할 때는 최종 1.2.0만 사용합니다.

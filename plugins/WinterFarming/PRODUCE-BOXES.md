# 감자 박스와 당근 박스

`WinterFarming-Produce-Boxes-1.0.0.zip`을 `plugins/ItemsAdder/`에 풉니다. 그다음 콘솔에서 `iareload`로 콘텐츠를 다시 읽고 `iazip`으로 팩을 생성합니다. 서버 리소스팩을 다시 적용한 뒤 아래 지급 명령어로 아이템을 확인합니다.

| 아이템 | ID | 조합 | 기준 판매가 |
| --- | --- | --- | --- |
| 감자 박스 | `winterfarming:potato_box` | 작업대 9칸에 감자를 하나씩 | 36원 |
| 당근 박스 | `winterfarming:carrot_box` | 작업대 9칸에 당근을 하나씩 | 36원 |

두 조합은 각각 박스 1개를 만듭니다. 박스는 상점에 판매하는 인벤토리 아이템입니다.

```text
/iaget winterfarming:potato_box
/iaget winterfarming:carrot_box
```

농작물 상점을 선택한 다음, 각각의 박스를 주 손에 들고 `/상점 등록`을 실행합니다. 기준 판매가만 설정할 때는 아래 명령을 사용합니다.

```text
/상점 수정 winterfarming:potato_box 판매 36
/상점 수정 winterfarming:carrot_box 판매 36
```

서버가 주아체 통합 리소스팩 ZIP을 고정 주소에서 배포하는 경우, [감자·당근 박스를 포함한 통합 리소스팩](../../artifacts/ChristmasVanillaPlus_ItemsAdder_Jua_1.21.11-Produce-Boxes.zip)으로 배포본을 교체하세요. 이 ZIP은 기존 통합팩의 다른 리소스를 포함합니다. `server.properties`에서 `resource-pack-sha1`을 지정했다면 새 ZIP의 SHA-1도 반영하세요.

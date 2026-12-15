# WinterHousingShare 1.0.0 검증

- Java 21 / Paper 1.21.11 대상 컴파일, JAR ZIP 무결성 확인.
- 실제 WorldGuard 7.0.16 도메인 단위 검사: 소유자만 변경, 공동 사용자 관리 거부, 소유자 추가·추방 거부, 중복 무변경, UUID·레거시 이름 제거, 저장 실패 시 UUID·기존 그룹·멤버 보존 및 롤백 확인.
- 격리 Paper 1.21.11 build 133 / Java 21 + 실제 WorldEdit 7.3.19·WorldGuard 7.0.16·WinterIdentity 1.0.1에서 검사.
- OP가 아닌 Player 프록시로 영문 캐시 계정 초대 → 한글 등록명 추방 → 한글 등록명 재초대 확인. 동일 UUID 대상.
- 공동 사용자의 추방 시도 거부, 소유자 유지, 알 수 없는 계정 거부, 한글 멤버 목록·자동완성, 청크 밖 관리 거부 확인.
- RegionManager 저장 후 디스크 재로드로 멤버 유지 확인. 재로드 뒤 영문 계정명 제거 확인.
- MEMBER_ACCESS_OK 및 HOUSING_SHARE_OK 확인.

통합 시험의 WinterNPC는 활성화 의존성 표시용 플러그인, ItemsAdder는 API 대체 구현을 사용했습니다. 보호 구역은 현재 WinterNPC와 같은 ID·청크 경계·소유자 형식으로 만들었습니다.
실제 접속자의 블록 설치·파괴와 다른 구역 플래그의 조합은 운영 서버에서 확인해야 합니다.

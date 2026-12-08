# 토너먼트

<img src="architecture/piki-architecture-4-tournament.png" width="100%" />

- **자동 매칭:** 시작 전 후보들을 비슷한 가격대끼리 자동 매칭하여 공정한 1:1 대진표를 생성합니다.
- **독립적인 진행:** 토너먼트 정의(`tournaments`)와 사용자별 진행 상태(`tournament_users`)를 분리하여, 여러 사용자가 각자의 속도로 플레이할 수 있습니다.
- **대진표 미저장 설계:** 대진표는 별도 테이블에 저장하지 않고, 참여자 ID와 라운드 번호 기반의 Seed를 통해 매번 동일한 순서를 계산합니다. 이를 통해 스키마 복잡도를 낮추고 새로고침 시에도 순서를 완벽히 복원합니다.

<img src="architecture/piki-architecture-4b-bracket.png" width="100%" />

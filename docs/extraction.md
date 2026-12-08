# 위시 등록과 상품 추출

<img src="architecture/extraction.svg" width="100%" />

- **통합 파이프라인:** 앱 공유, 이미지, 링크 등 어떤 경로로 진입하든 동일한 파이프라인을 거칩니다. core가 출처 몰을 판정하고, extractor가 몰별 규칙과 구조화 데이터(JSON-LD · OpenGraph)로 추출한 뒤 부족한 필드만 LLM으로 보완합니다. JS 렌더링이 필요한 몰은 renderer를 경유합니다.
- **버전 관리:** 추출 결과는 덮어쓰지 않고 `ItemSnapshot` 형태로 이력을 누적하여 가격 및 이름 변경 추이를 기록합니다.
- **비동기 추출:** core는 위시와 파싱 요청을 저장한 트랜잭션이 커밋된 뒤에 요청을 Redis Streams(`parse:requests`)로 보냅니다. extractor가 결과를 `parse:results`에 쓰면 core가 읽어 반영합니다. 추출이 오래 걸려도 DB 트랜잭션을 잡지 않습니다.

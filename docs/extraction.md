# 위시 등록과 상품 추출

<img src="architecture/piki-architecture-3-wishlist.png" width="100%" />

- **통합 파이프라인:** 앱 공유, 이미지, 링크 등 어떤 경로로 진입하든 동일한 파이프라인을 거칩니다. core가 출처 몰을 판정하고, extractor가 구조화 파싱을 수행한 뒤 부족한 필드를 LLM으로 보완합니다. JS 렌더링이 필요한 몰은 renderer를 경유합니다.
- **버전 관리:** 추출 결과는 덮어쓰지 않고 `ItemSnapshot` 형태로 이력을 누적하여 가격 및 이름 변경 추이를 기록합니다.
- **비동기 추출:** core는 추출 요청을 Redis Streams로 보내고 결과를 스트림으로 받아 반영합니다. 추출이 오래 걸려도 DB 트랜잭션을 잡지 않습니다.

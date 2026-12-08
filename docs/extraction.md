# 위시 등록과 상품 추출

<img src="architecture/extraction.svg" width="100%" />

## 접수

- 위시와 파싱 요청을 한 트랜잭션에 저장
- API 응답은 추출 완료 전에 나감
- 추출 요청은 커밋 뒤에만 `parse:requests` 에 기록

## 추출

- 출처 몰 판정은 core, 몰별 추출 규칙 적용은 extractor
- 몰별 규칙 우선, JSON-LD · OpenGraph 로 빈칸 채움
- 모자란 필드만 LLM(Gemini)

## 반영

- 결과는 덮어쓰지 않고 `ItemSnapshot` 버전으로 쌓임
- 이미 닫힌 요청의 결과는 버림

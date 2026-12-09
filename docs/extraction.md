# 위시 등록과 상품 추출

<img src="architecture/extraction.svg" width="100%" />

- 앱 공유 · 링크 · 이미지 모두 같은 파싱 요청(`item_parse_requests`)으로 들어감
- 출처 몰 판정은 응답 표시용, 파싱 경로와 무관
- 리다이렉트 · 짧은 링크는 extractor 가 따라가고 최종 주소(`final_url`)를 돌려줌

## 1. 등록 시 중복 제거

<img src="architecture/extraction-register.svg" width="100%" />

### 판정 기준

- 이미 등록: 정체 URL(`items.canonical_url`)이 내 위시의 item 과 같음 또는 정규화 입력(`item_parse_requests.normalized_input`)이 내 위시 이력과 같음
  - 정규화 입력은 짧은 링크처럼 정체 URL 을 아직 모르는 입력을 잡음
- 정규화: https · host 필수, 768자 제한, fragment · 추적 파라미터 · 끝 `/` 제거, 파라미터 정렬, zigzag `/p/{id}` 접기
- 토너먼트 후보: 토너먼트 행 잠금, 정원 확인 뒤 같은 두 키로 재확인
- 이미지: 같은 잠금 안에서 이미 요청한 업로드 키 제외
- BLOCKED 입력(주로 새로고침): 카드 · 요청 저장 뒤 같은 트랜잭션에서 FAILED, 스트림 전송 없음
- 같은 링크가 동시에 들어와도 요청을 합치지 않음. 반영 단계에서 같은 item 으로 판명되면 병합

### 순서 규칙

| 규칙 | 막는 문제 |
|---|---|
| 사용자 행 잠금이 트랜잭션 첫 문장 | REPEATABLE READ 에서 잠금 전 읽기가 스냅샷을 고정해 그 사이 커밋된 등록을 놓침 |
| 잠금 뒤 중복 재확인 | 첫 확인과 잠금 사이에 들어온 같은 등록 |
| 중복 확인 · 접근 정책이 할당량 차감보다 먼저 | 409 · 400 으로 끝날 요청의 할당량 소모 |
| 카드는 상품 확정 전까지 item 을 가리키지 않음 | 다른 짧은 링크로 들어와 같은 정체 URL 로 판명된 카드의 409 |
| 이벤트는 트랜잭션 안에서 기록, 전송은 커밋 뒤 | 롤백된 행에 대한 추출 요청 |

## 2. extractor 추출 전략

<img src="architecture/extraction-extractor.svg" width="100%" />

### 렌더로 넘어가는 조건

| 조건 | 렌더 실패 시 |
|---|---|
| 입력 주소의 첫 host 규칙이 RENDER | 정적 가져오기 없이 시작, 실패하면 요청 실패 |
| 받은 문서가 RENDER 규칙(marker · 짧은 링크) 대상 | 정적 문서로 응답 |
| 승격 가능한 가져오기 실패 · 빈 페이지(보이는 글자 300 미만) | 요청 실패 |
| 필수 필드(이름 · 이미지 · 현재가) 누락 | 정적 부분 결과로 응답 (extractor#181) |
| 정가 숨김 | 정적 결과와 LLM 마지막 수단 |

- 렌더 실패 뒤 다시 승격하지 않음
- 값이 하나도 없으면 `UNTRUSTWORTHY_VALUE`, 일부만 있으면 성공(core 에서 INCOMPLETE)

### 순서 규칙

| 규칙 | 막는 문제 |
|---|---|
| 처리 권한을 먼저 잡고 읽기 | 읽은 뒤 대기하다 회수 기준(150초)을 넘겨 같은 요청이 두 번 처리됨 |
| 첫 읽기 전에 정책 적재 | 기동 직후 요청의 기본 정책 처리 |
| 결과 `XADD` 뒤 `XACKDEL` | 둘 사이 프로세스 종료 시 요청 유실 |
| 렌더 우선 규칙을 정적 가져오기보다 먼저 | 버려질 정적 가져오기 |
| 차단 도메인 검사를 첫 화면 · 홉 수 검사보다 먼저 | 승격된 렌더가 같은 차단 목적지로 이동 |
| 홉마다 고정한 DNS 결과로 SSRF 검사 | DNS rebinding |
| 렌더 후보에서 사이트 첫 화면 홉을 파싱 전에 제외 | 첫 화면 추천 상품의 JSON-LD 를 상품으로 오인 |
| DOM 후보를 원문보다, 마지막 홉부터 | 렌더 전 원문의 빈 값 채택 |
| 몰별 규칙 값이 공통 값보다 우선, LLM 은 빈 필드만 | LLM 이 규칙 값을 덮음 |
| LLM 입력 검사를 스크립트 정리보다 먼저 | 정리가 데이터 스크립트를 지워 빈 페이지로 오판 |

## 3. 결과 반영 순서

<img src="architecture/extraction-apply.svg" width="100%" />

- 버전(`item_snapshots`)은 값이 같아도 항상 추가
- 같은 사용자 · 같은 토너먼트가 이미 그 item 을 가지면 메모 복사(위시) 뒤 이 카드 soft delete
- 이름 · 이미지 · 현재가가 모두 있으면 `ItemParsingCompleted`, 아니면 `ItemParsingIncomplete`, 병합이면 둘 다 없음
- 유니크 키 충돌은 종류와 무관하게 새 트랜잭션에서 1회 재시도
- 변환 실패 · `IllegalArgumentException` · `IllegalStateException` 은 실패 처리, 그 밖의 예외는 메시지 재배달

### 순서 규칙

| 규칙 | 막는 문제 |
|---|---|
| 요청 행을 PENDING 조건으로 먼저 잠금 | 재배달된 결과나 마감 처리와 겹친 결과의 두 번 반영 |
| 카드 잠금을 item 결정보다 먼저 | 탈퇴 등으로 지워진 카드에 남는 부작용 |
| item 행 잠금 뒤 버전 추가 | 토너먼트 시작 시각 스냅샷과 새 버전의 끼어듦 |
| 재시도는 트랜잭션 밖에서 | 같은 정체 URL 의 동시 생성. 새 트랜잭션에서만 먼저 커밋된 행이 보임 |
| 결과 로그 · 메트릭은 트랜잭션 확정 뒤 | 롤백된 반영의 집계 |

### 알림

| 이벤트 | 알림 |
|---|---|
| `ItemParsingCompleted` | COMPLETED · REFRESH_COMPLETED · RECOVERED(이 버전으로 READY 가 된 다른 카드) |
| `ItemParsingIncomplete` | INCOMPLETE |
| `ItemParsingFailed` | FAILED · REFRESH_FAILED |
| `ItemSlotMerged` | ITEM_PARSING_MERGED |

- 모두 커밋 뒤 비동기, 알림 저장 뒤 SSE · FCM
- 토너먼트 참여자 화면은 `TournamentItemParsed` · `TournamentItemMerged` 조용한 SSE 로 갱신

## 4. 파싱 요청 수명

<img src="architecture/extraction-request.svg" width="100%" />

| 값 | 크기 | 관계 | 정본 |
|---|---|---|---|
| LINK 추출 예산 | 85초 | 호출자 read 90초에서 5초 여유 | extractor `ExtractionDeadline` |
| extractor 처리 제한 | 120초 | 85초 + max(LLM 30초, 렌더 22초) 이상, 기동 시 검사 | infra `extraction.proto` |
| 회수 기준 | 150초 | 처리 제한보다 길어야 처리 중인 요청을 회수하지 않음 | infra `extraction.proto` |
| 배달 횟수 | 2회 | 두 번 끝나지 못한 요청이 다시 회수되면 `DELIVERY_EXHAUSTED` | infra `extraction.proto` |
| core 마감 | 600초 | 60초마다 600초 넘은 PENDING 을 FAILED | infra `extraction.proto` |
| core 결과 재배달 | 6회 | 중복 결과는 PENDING 조건으로 버림 | core `event-publication.properties` |

## 5. 카드 상태

<img src="architecture/card-status.svg" width="100%" />

- 표시 버전: 내 버전과 그 item 의 최신 기계 추출 READY 버전 중 새것
  - 다른 사용자가 READY 버전을 만들면 INCOMPLETE 카드가 READY (RECOVERED 알림)
- 새로고침 중: 최신 요청이 PENDING, 토너먼트 시작 뒤에는 표시 없음
- FAILED 카드 새로고침은 409, 직접 입력하면 item 생성
- 토너먼트 후보 값은 시작 시각 기준 버전

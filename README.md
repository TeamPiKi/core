<img alt="PiKi 배너" src="https://raw.githubusercontent.com/TeamPiKi/client/dev/docs/images/banner.png" />

# PiKi · core

쌓아둔 위시템을 토너먼트로 비교해 고르는 서비스 [PiKi](https://piki.day) 의 백엔드 API 서버입니다. 위시 · 토너먼트 · 사용자 API 를 제공하고 상품 추출 요청을 발행합니다.

서비스 소개 · 화면 · 팀은 [TeamPiKi 조직 프로필](https://github.com/TeamPiKi)에 있습니다.

![version](https://img.shields.io/github/v/release/TeamPiKi/core?label=version&color=0EA5E9)

## 시스템 지도

| 레포 | 역할 | 스택 |
|---|---|---|
| [client](https://github.com/TeamPiKi/client) | 앱 클라이언트 | iOS · Android · Web |
| **core** (본 레포) | 백엔드 API 서버 · 백오피스 | Kotlin · Spring Boot · MySQL · Redis |
| [extractor](https://github.com/TeamPiKi/extractor) | 상품 추출 (페이지 가져오기 · 구조화 파싱 · LLM 보완) | Java · Spring Boot · Gemini |
| renderer <sup>private</sup> | JS 로 그려지는 페이지의 브라우저 렌더링 | Python · FastAPI · Chrome |
| [infra](https://github.com/TeamPiKi/infra) | 서비스 간 계약 · 배포 블록 · 개발 규약의 정본 | Bash · Protobuf |

<img src="docs/architecture/overview.svg" width="100%" />

- DB 박스(MySQL · Redis)는 dev · prod 환경별로 분리
- 운영 알림 · 백오피스 접근 승인은 Discord, 메트릭 · 로그 · 트레이스는 Grafana Cloud

## 핵심 설계

### 같은 상품은 한 번만 담김

<img src="docs/architecture/extraction-register.svg" width="100%" />

- 링크를 정규화해 비교. 추적 파라미터 · fragment 제거, 파라미터 정렬
- 짧은 링크처럼 최종 주소를 아직 모르는 입력은 정규화한 입력끼리 먼저 비교
- 카드는 상품이 확정되기 전까지 상품을 가리키지 않음
- 서로 다른 링크가 같은 상품으로 판명되면 결과를 반영할 때 한 카드로 병합

### 추출값은 덮어쓰지 않고 버전으로 쌓임

<img src="docs/architecture/card-status.svg" width="100%" />

- 추출할 때마다 새 버전(`ItemSnapshot`)을 추가해 가격 · 이름 이력 보존
- 카드에 상태 칸 없음. 버전과 최근 파싱 요청에서 매번 계산
- 다른 사용자의 추출이 성공하면 같은 상품을 담은 내 미완성 카드도 함께 완성
- 토너먼트 후보의 값은 시작 시각까지의 버전으로 고정

### 토너먼트는 참여자마다 따로 진행

<img src="docs/architecture/tournament.svg" width="100%" />

- 게스트는 가입 없이 초대 코드로 합류. 주최자 포함 8명까지
- 후보는 참여자 누구나 담고 시작은 주최자
- 주최자가 시작한 뒤 각 참여자는 자기 속도로 따로 진행
- 그룹 결과는 본인이 완주하고 완주자가 2명 이상일 때 공개
- 플레이 링크는 주최자 완주 뒤 14일 유지

### 대진표는 저장하지 않음

<img src="docs/architecture/bracket.svg" width="100%" />

- 대진표 테이블 · seed 저장 없음. 참여자와 라운드에서 요청마다 같은 대진을 다시 계산
- 새로고침해도 같은 순서 · 같은 부전승
- 인원이 2의 거듭제곱이 아니면 첫 라운드 부전승으로 맞춤 (6명이면 매치 2, 부전승 2)
- 계산한 대진에 없는 조합의 기록은 거절, 같은 기록의 재요청은 멱등

### 추출 요청은 비동기로 보내고 잃지 않음

<img src="docs/architecture/extraction-request.svg" width="100%" />

- 위시 등록은 바로 응답하고 추출은 Redis Streams 로 extractor 에 전달
- 요청 이벤트는 등록과 같은 트랜잭션에서 기록하고 커밋 뒤 전송. 롤백된 등록은 추출 요청을 남기지 않음
- 처리 제한 · 회수 기준 · 마감 시간의 크기 관계는 infra 의 계약 한 곳에 두고 extractor 가 기동할 때 검사
- 결과가 끝내 오지 않은 요청은 10분 뒤 실패로 닫음
- 수집하지 않는 사이트 목록이 있음. 그 사이트의 페이지에는 요청을 보내지 않음
  - 그 사이트 링크는 위시 등록 단계에서 거절
  - 다른 링크가 리다이렉트로 그 사이트에 도착하는 경우도 페이지 요청 전에 거름

### 사용자가 준 링크로 내부망에 닿지 못함

- 사용자가 넣은 링크를 서버가 대신 여는 서비스라, 링크가 내부 주소로 이어지면 내부망이 노출됨
- 링크의 글자가 아니라 실제로 연결되는 IP 를 판정. `127.1` · `2130706433` 같은 표기는 글자 검사를 통과하지만 브라우저는 `127.0.0.1` 로 연결
- extractor 는 리다이렉트마다 이름을 IP 로 풀어 판정하고 그 IP 로만 연결
- renderer 는 평문 http 응답마다 브라우저가 실제로 연결한 IP 를 판정. https 응답은 내부 서버가 그 이름의 공개 인증서를 낼 수 없어 판정에서 뺌
- 서버 방화벽이 컨테이너에서 내부 대역으로 나가는 연결을 한 번 더 막음
- 내부 대역 목록은 infra 한 곳에 두고 두 서비스와 방화벽이 함께 사용

### 서비스 간 요청 · 응답 모양은 한 곳에 둠

- core(Kotlin) · extractor(Java) · renderer(Python)가 주고받는 요청 · 응답의 정본은 infra 의 protobuf 하나
- 세 서비스 모두 HTTP 요청 · 응답을 빌드 때 정본에서 생성한 클래스로 처리. 필드를 바꾸면 정본 한 곳만 고침
- core 가 Redis 스트림으로 주고받는 파싱 요청 · 결과만 손으로 쓴 클래스
  - 이벤트 발행 기록 저장과 리스너 어노테이션 인자가 생성 클래스를 그대로 쓰지 못함
  - CI 의 계약 테스트가 정본의 필드 이름 · 스트림 이름과 대조
- HTTP 본문은 protobuf 의 JSON 형식. 로그와 디버깅에서 그대로 읽힘

### 게스트로 먼저 쓰고 나중에 가입

<img src="docs/architecture/auth.svg" width="100%" />

- 가입 없이 게스트로 토너먼트에 참여
- 처음 연결하는 소셜 계정이면 게스트 계정을 그대로 회원으로 승격. 사용자 id 유지
- 이미 가입된 소셜 계정이면 그 회원으로 로그인하고 게스트의 토너먼트 참여를 회원으로 이전
- 토큰은 앱이면 응답 본문, 웹이면 HttpOnly 쿠키로 전달
- refresh 토큰은 기기마다 따로 관리. 로그아웃은 그 기기만 끊음
- 탈퇴 직후 아직 유효한 access 토큰도 거부

### 서버에 SSH 포트가 열려 있지 않음

- 서버 보안 그룹에 22번 인바운드 없음. 인터넷에서 서버로 SSH 접속을 시도할 경로 없음
- 배포 작업과 사람의 접속은 모두 AWS SSM 을 거친 SSH. 접속에 AWS 권한과 SSH 키가 둘 다 필요
- 시크릿은 서버가 인스턴스 프로파일로 SSM Parameter Store 에서 조회
- 백오피스는 Discord 에서 허용된 계정이 받은 일회용 링크로만 열림. 링크를 연 IP 와 그 세션이 둘 다 맞아야 접근

## 명세

- [실시간 알림 (SSE)](docs/notification-sse.md): 클라이언트용 명세
- [스키마](docs/schema): 테이블 · 관계 ER, Flyway 마이그레이션에서 자동 생성
- [서비스 간 계약](https://github.com/TeamPiKi/infra): infra 의 protobuf 정본

## 스택

Kotlin · Spring Boot · MySQL(Flyway) · Redis · AWS(EC2 · S3 · ECR) · Docker · GitHub Actions · Terraform · Grafana Cloud(OpenTelemetry)

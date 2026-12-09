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

## 설계 결정

| 결정 | 버린 대안 | 근거 |
|---|---|---|
| 테이블 간 FK 제약 없이 ID 로만 참조하고 무결성은 서비스 계층에서 검증 | DB FK 제약 | [#134](https://github.com/TeamPiKi/core/pull/134) |
| 추출 결과를 덮어쓰지 않고 `ItemSnapshot` 버전으로 쌓음 | 상품 행 제자리 갱신 | [#362](https://github.com/TeamPiKi/core/issues/362) |
| 대진표를 저장하지 않고 참여자 ID · 라운드 seed 로 매번 계산 | 순서 DB 저장 · 요청마다 무상태 랜덤 | [#835](https://github.com/TeamPiKi/core/pull/835) |
| 추출 요청을 Redis Streams 로 비동기 전달 | DB 폴링 큐 · Kafka · Redis pub/sub | [#1313](https://github.com/TeamPiKi/core/pull/1313) |
| 서비스마다 실제 연결 주소를 검사하고 서버 방화벽이 내부 대역을 막음. 내부 대역 목록은 infra 한 곳 | 앱에서 DNS 를 먼저 풀어 검사 | [extractor#112](https://github.com/TeamPiKi/extractor/pull/112) · [infra#138](https://github.com/TeamPiKi/infra/pull/138) |
| 차단 도메인 목록은 core 가 원장. extractor 는 Redis 정책 배포본에서 읽고 renderer 에는 요청마다 실어 리다이렉트 목적지까지 차단 | renderer 도 Redis 에서 조회 (렌더 서버에 저장소 접속 경로가 생김) | [#1284](https://github.com/TeamPiKi/core/pull/1284) · [#1313](https://github.com/TeamPiKi/core/pull/1313) |
| 서비스 간 요청 · 응답 모양을 infra 의 protobuf 정본에서 생성. 전송은 JSON 유지 | 레포마다 DTO 손 복제 | [infra#88](https://github.com/TeamPiKi/infra/pull/88) |
| 배포 작업이 AWS SSM 으로 서버에 접속하고 SSH 포트는 열지 않음 | 배포 때 러너 IP 에 SSH 임시 개방 | [#1209](https://github.com/TeamPiKi/core/pull/1209) |
| prod 는 `dev` 커밋을 `main` 으로 fast-forward 승격 | squash 승격 PR | [#603](https://github.com/TeamPiKi/core/pull/603) |

## 도메인 용어

| 용어 | 뜻 |
|---|---|
| `item` | 상품의 고유 정체성. 링크는 정체 URL, 이미지는 업로드 키. 파싱 성공이나 사용자 입력으로 확정 |
| `ItemSnapshot` | `item` 의 추출값 한 버전 |
| `wish` · `tournament_item` | 사용자가 담은 카드. 상품이 확정되기 전에는 `item` 을 가리키지 않음 |
| `product` | 외부 경계(쇼핑몰 · extractor)를 가리키는 이름. 우리 엔티티는 `item` |

- 카드의 상태는 버전과 최근 파싱 요청에서 계산합니다.
- 시작한 토너먼트의 값은 시작 시각까지의 버전으로 계산합니다.

## 문서

| 문서 | 내용 |
|---|---|
| [인증](docs/auth.md) | 소셜 · 게스트 로그인, 토큰 관리 |
| [위시 등록과 상품 추출](docs/extraction.md) | 추출 파이프라인, 버전 관리 |
| [토너먼트](docs/tournament.md) | 대진 매칭, 진행 상태 분리 |
| [배포와 운영](docs/deploy.md) | 배포 · 승격, 백오피스 |
| [실시간 알림 (SSE)](docs/notification-sse.md) | 클라이언트용 SSE 명세 |
| [스키마](docs/schema) | 테이블 · 관계 ER, Flyway 마이그레이션에서 자동 생성 |
| [서비스 간 계약](https://github.com/TeamPiKi/infra) | infra 의 protobuf 정본 |

## 스택

Kotlin · Spring Boot · MySQL(Flyway) · Redis · AWS(EC2 · S3 · ECR) · Docker · GitHub Actions · Terraform · Grafana Cloud(OpenTelemetry)

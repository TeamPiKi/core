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

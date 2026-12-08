# 배포와 운영

<img src="architecture/piki-architecture-5-deploy.png" width="100%" />

- **브랜치 전략:** `dev` 머지 시 자동 배포되며, prod는 `Promote` 워크플로를 통해 `dev` 커밋을 `main`으로 Fast-forward 승격합니다.
- **보안 및 시크릿:** 배포 러너는 AWS SSM Session Manager를 거쳐 서버에 접속하므로 SSH 포트를 인터넷에 열지 않습니다. 런타임 시크릿은 AWS SSM Parameter Store를 통해 인스턴스 프로파일로 직접 주입받습니다.
- **마이그레이션 안전장치:** Flyway 기반 앱 부팅 시 마이그레이션을 수행하며, 승격 전 프리플라이트 검증을 통해 장애 요인을 사전에 차단합니다.

## 백오피스

서버에서 Thymeleaf를 활용하여 운영 화면을 직접 서빙하며, 공지사항, 알림 템플릿, 추출 정책, 출처 몰, 아이템 쿼터, 디버그 로그 등을 관리합니다. 접근은 Discord 연동을 통한 IP Grant 인증 기반으로 통제됩니다.

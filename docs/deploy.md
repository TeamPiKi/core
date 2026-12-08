# 배포와 운영

<img src="architecture/deploy.svg" width="100%" />

## 배포 시작 경로

- PR CI 의 test 는 Testcontainers 로 실제 MySQL 사용
- dev: 머지 후 CI 성공 시 자동 배포, CI 의 JAR 재사용
- prod: Promote 가 `main` 을 fast-forward 하고 같은 sha 로 배포 실행
- prod 배포 성공 후 GitHub Release 태그 생성

## 중단 조건

- preflight 실패 시 승인 단계 없음
- 승인 후 recheck 실패 시 `main` 변경 없음
- Flyway · 헬스체크 · 전환 검증 실패 시 새 슬롯만 정리, 기존 슬롯 유지

## 시크릿 · 알림

- 시크릿은 박스가 인스턴스 프로파일로 SSM Parameter Store 에서 조회
- 박스 보안 그룹에 22번 인바운드 없음
- Discord 알림: 승인 대기 · 배포 성공 · 실패 · 릴리스

## 백오피스

- 운영 화면은 core 의 Thymeleaf 렌더링
- 공지 · 알림 템플릿 · 추출 정책 · 출처 몰 · 아이템 쿼터 · 디버그 로그 관리
- 접근은 Discord 에서 승인한 IP 만 허용

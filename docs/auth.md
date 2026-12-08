# 인증

<img src="architecture/piki-architecture-2-auth.png" width="100%" />

- **지원 제공자:** Google, Kakao, Apple 및 게스트 로그인
- **토큰 관리:** Redis를 통해 재발급용 Refresh 토큰, 탈퇴 즉시 무효화를 위한 블랙리스트, CSRF 방지용 1회성 OAuth State를 관리합니다.
- **클라이언트 대응:** 클라이언트 타입에 따라 토큰을 응답 바디 또는 쿠키로 전달합니다.

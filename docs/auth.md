# 인증

<img src="architecture/auth.svg" width="100%" />

## 토큰 전달

- `X-Client-Type: app` 이면 응답 body
- 헤더가 없거나 `web` 이면 HttpOnly 쿠키
- 이후 요청은 `Authorization` 헤더 우선, 없으면 `access_token` 쿠키

## Redis

- oauth state: 인가 URL 발급 때 저장, 로그인 때 DEL 로 1회 소비
- refresh: 재발급 때 교체, 로그아웃은 해당 기기 세션만 삭제
- 탈퇴 마커: 탈퇴 직후 남은 access 토큰 거부

## 게스트

- 처음 연결하는 소셜 계정이면 게스트 계정을 회원으로 승격 (userId 유지)
- 이미 가입된 소셜 계정이면 그 회원으로 로그인하고 게스트의 토너먼트 참여를 회원으로 이전

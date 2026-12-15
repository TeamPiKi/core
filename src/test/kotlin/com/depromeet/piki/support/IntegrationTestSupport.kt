package com.depromeet.piki.support

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import

// - scheduling.enabled=false: @Scheduled 등록 자체를 막는다(SchedulingConfig). 배경 tick 은 다른 테스트가 커밋한 행을
//   건드려 결정적 검증을 깨뜨린다(#1080). 주기 작업이 필요한 테스트는 진입점을 직접 호출한다.
// - admin.discord-metrics-channel-id·admin.discord-bot-token: 공백이면 주간 리포트가 SKIPPED 로 빠져 실제 게시
//   경로(SENT)를 타지 않는다. 실제 Discord 호출은 StubDiscordMessageSender(@Primary)가 막는다.
// - admin.grant-signing-key: 공백이면 GrantTokenCodec.verify 가 항상 null 이라 grant 링크 흐름(토큰 소비 →
//   allowlist 등록 → 세션 확립)이 통째로 막힌다.
// - admin.grant-hosts.dev: 링크를 조립하는 쪽(슬래시커맨드·신고 알림 버튼)은 이 맵에서 host 를 찾는다. 비면
//   "지원하지 않는 환경" 으로 거부돼 발급 경로를 검증할 수 없다. 값은 쓰이지 않고 조립 결과만 단언한다.
// - modulith.events.redis·redis-streams: 라이브러리의 재전송과 이어받기는 @Scheduled 가 아니라 테스트에서도 돎. 운영의 30초를 기다리지 않도록 줄임
@SpringBootTest(
    properties = [
        "scheduling.enabled=false",
        "modulith.events.redis.resubmit-interval=1s",
        "redis-streams.reclaim.interval=1s",
        "redis-streams.reclaim.abandoned-after=1s",
        "admin.enabled=true",
        "admin.local-bypass=true",
        "admin.discord-metrics-channel-id=test-metrics-channel",
        "admin.discord-bot-token=test-bot-token",
        "admin.grant-signing-key=test-grant-signing-key",
        "admin.grant-hosts.dev=https://dev.test.local",
        "admin.ops-bot-token=test-ops-bot-token",
    ],
)
@Import(TestcontainersConfig::class, IntegrationStubs::class)
abstract class IntegrationTestSupport

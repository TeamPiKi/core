package com.depromeet.piki.notification.service

import com.depromeet.piki.notification.domain.Notification
import com.depromeet.piki.notification.domain.NotificationType
import com.depromeet.piki.notification.fcm.domain.UserDevice
import com.depromeet.piki.notification.fcm.repository.UserDeviceRepository
import com.depromeet.piki.notification.repository.NotificationRepository
import com.depromeet.piki.notification.repository.NotificationTemplateJpaRepository
import com.depromeet.piki.support.IntegrationTestSupport
import com.depromeet.piki.support.StubFcmMessageSender
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// 발송 채널(#245)을 실제 빈으로 검증한다. 도메인 publish -> dispatcher -> 채널 리스트 순회는 토대(#288)가 덮으므로,
// 여기서는 PushNotificationChannel 이 그 리스트에 합류하는지 + 토큰 조회·멀티캐스트 위임·죽은 토큰 정리를 검증한다.
// 외부 FCM 호출만 StubFcmMessageSender 로 격리하고(onSend 람다), 토큰 저장소·정리는 실제 DB(Testcontainers)다.
// 전달 토큰·호출 여부는 각 테스트의 onSend 람다에 캡처해 그 메서드만으로 시나리오가 완결되게 한다.
@Transactional
class PushNotificationChannelIntegrationTest : IntegrationTestSupport() {
    @Autowired private lateinit var pushNotificationChannel: PushNotificationChannel

    @Autowired private lateinit var userDeviceRepository: UserDeviceRepository

    @Autowired private lateinit var notificationRepository: NotificationRepository

    @Autowired private lateinit var stubFcmMessageSender: StubFcmMessageSender

    @Autowired private lateinit var templateRepository: NotificationTemplateJpaRepository

    @Autowired private lateinit var templateProvider: DbNotificationTemplateProvider

    private fun saveNotification(userId: UUID): Notification =
        notificationRepository.save(
            Notification(
                userId = userId,
                type = NotificationType.ITEM_PARSING_COMPLETED,
                title = "파싱 완료",
                body = "상품 정보가 준비됐어요",
                refId = 1L,
            ),
        )

    @Test
    fun `채널로 보내면 그 유저의 모든 기기 토큰으로 멀티캐스트 발송한다`() {
        val userId = UUID.randomUUID()
        userDeviceRepository.save(UserDevice(userId = userId, deviceId = "device-1", fcmToken = "token-1"))
        userDeviceRepository.save(UserDevice(userId = userId, deviceId = "device-2", fcmToken = "token-2"))
        var captured: List<String>? = null
        stubFcmMessageSender.onSend = { tokens, _, _ ->
            captured = tokens
            emptyList()
        }

        pushNotificationChannel.send(userId, saveNotification(userId))

        assertEquals(setOf("token-1", "token-2"), captured?.toSet())
    }

    @Test
    fun `발송 시 수신자의 전체 안읽음 수를 badge 로 싣는다`() {
        val userId = UUID.randomUUID()
        userDeviceRepository.save(UserDevice(userId = userId, deviceId = "device-1", fcmToken = "token-1"))
        // 안읽음 2건을 미리 쌓고, send 가 방금 도착분(아래 saveNotification)까지 포함해 전체 안읽음 수를 badge 로 싣는지 본다.
        repeat(2) { saveNotification(userId) }
        var capturedBadge: Int? = null
        stubFcmMessageSender.onSend = { _, _, badge ->
            capturedBadge = badge
            emptyList()
        }

        pushNotificationChannel.send(userId, saveNotification(userId))

        assertEquals(3, capturedBadge)
    }

    @Test
    fun `발송 결과 죽은 토큰은 user_devices 에서 정리된다`() {
        val userId = UUID.randomUUID()
        userDeviceRepository.save(UserDevice(userId = userId, deviceId = "device-1", fcmToken = "live-token"))
        userDeviceRepository.save(UserDevice(userId = userId, deviceId = "device-2", fcmToken = "dead-token"))
        stubFcmMessageSender.onSend = { _, _, _ -> listOf("dead-token") }

        pushNotificationChannel.send(userId, saveNotification(userId))

        val remaining = userDeviceRepository.findAllByUserId(userId).map { it.fcmToken }
        assertEquals(listOf("live-token"), remaining)
    }

    // syncBadge 는 @Async(notificationExecutor)라 별도 워커 스레드·새 트랜잭션에서 돈다 — @Transactional 자동 롤백
    // 컨텍스트의 미커밋 데이터를 워커가 못 보므로 여기서 검증할 수 없다. silent badge 동기화 검증은
    // NotificationBadgeSyncAsyncIntegrationTest(실제 커밋 + Awaitility)로 옮겼다.

    @Test
    fun `토큰이 없는 유저면 외부 발송을 시도하지 않는다`() {
        val userId = UUID.randomUUID()
        var called = false
        stubFcmMessageSender.onSend = { _, _, _ ->
            called = true
            emptyList()
        }

        pushNotificationChannel.send(userId, saveNotification(userId))

        assertFalse(called)
    }

    @Test
    fun `백오피스에서 푸시를 끈 타입은 토큰이 있어도 외부 발송을 시도하지 않는다`() {
        // 발송 여부는 정적 정책이 아니라 DB(push_enabled)에서 온다 — 시드 기본 on 인 ITEM_PARSING_COMPLETED 를
        // off 로 토글하고 reload 하면, 채널이 캐시에서 off 를 읽어 토큰이 있어도 발송을 건너뛴다(동적 라우팅의 본질).
        val type = NotificationType.ITEM_PARSING_COMPLETED
        val entity = templateRepository.findById(type).orElseThrow()
        val title = entity.titleTemplate
        val body = entity.bodyTemplate
        val userId = UUID.randomUUID()
        userDeviceRepository.save(UserDevice(userId = userId, deviceId = "device-1", fcmToken = "token-1"))
        var called = false
        stubFcmMessageSender.onSend = { _, _, _ ->
            called = true
            emptyList()
        }
        try {
            entity.update(title, body, pushEnabled = false)
            templateRepository.saveAndFlush(entity)
            templateProvider.reload()

            pushNotificationChannel.send(userId, saveNotification(userId))

            assertFalse(called)
        } finally {
            // 컨텍스트 공유 캐시는 트랜잭션 롤백으로 안 되돌아가므로, DB·캐시를 시드 기본(push on)으로 복구해 다른 테스트에 누수되지 않게 한다.
            entity.update(title, body, pushEnabled = true)
            templateRepository.saveAndFlush(entity)
            templateProvider.reload()
        }
    }
}

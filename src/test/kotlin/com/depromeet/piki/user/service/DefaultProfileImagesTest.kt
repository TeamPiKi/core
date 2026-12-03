package com.depromeet.piki.user.service

import com.depromeet.piki.common.storage.S3Properties
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// URL 조립은 publicBaseUrl 외 의존이 없는 순수 로직이라 Spring 없이 단위 테스트로 형식·범위를 망라한다.
class DefaultProfileImagesTest {
    private fun defaultProfileImages(publicBaseUrl: String): DefaultProfileImages =
        DefaultProfileImages(
            S3Properties(bucket = "piki-assets", publicBaseUrl = publicBaseUrl),
        )

    @Test
    fun `urlOf 는 publicBaseUrl 과 defaults profile 경로 png 를 조립한다`() {
        val images = defaultProfileImages("https://piki.s3.ap-northeast-2.amazonaws.com")

        assertEquals("https://piki.s3.ap-northeast-2.amazonaws.com/defaults/user-profile-1.png", images.urlOf(1))
        assertEquals("https://piki.s3.ap-northeast-2.amazonaws.com/defaults/user-profile-4.png", images.urlOf(4))
    }

    @Test
    fun `publicBaseUrl 끝 슬래시는 무시해 슬래시가 중복되지 않는다`() {
        val images = defaultProfileImages("https://piki.s3.ap-northeast-2.amazonaws.com/")

        assertEquals("https://piki.s3.ap-northeast-2.amazonaws.com/defaults/user-profile-2.png", images.urlOf(2))
    }

    @Test
    fun `random 은 항상 publicBaseUrl + defaults profile 1부터 COUNT 까지 png 형식 URL 을 돌려준다`() {
        val base = "https://piki.s3.ap-northeast-2.amazonaws.com"
        val images = defaultProfileImages(base)
        val expected = (1..DefaultProfileImages.COUNT).map { "$base/defaults/user-profile-$it.png" }.toSet()

        // 여러 번 호출해 4종 범위 안에만 떨어지는지 확인한다.
        val produced = (1..200).map { images.random() }.toSet()

        assertTrue(produced.all { it in expected }, "random() 이 기본 아바타 4종 범위를 벗어났다: $produced")
    }

    @Test
    fun `deleted 는 publicBaseUrl 과 defaults 탈퇴 아바타 png 를 조립한다`() {
        val images = defaultProfileImages("https://piki.s3.ap-northeast-2.amazonaws.com")

        assertEquals("https://piki.s3.ap-northeast-2.amazonaws.com/defaults/user-deleted.png", images.deleted())
    }

    @Test
    fun `deleted 도 publicBaseUrl 끝 슬래시를 무시해 슬래시가 중복되지 않는다`() {
        val images = defaultProfileImages("https://piki.s3.ap-northeast-2.amazonaws.com/")

        assertEquals("https://piki.s3.ap-northeast-2.amazonaws.com/defaults/user-deleted.png", images.deleted())
    }

    @Test
    fun `masked 는 publicBaseUrl 과 defaults 마스킹 아바타 png 를 조립한다`() {
        val images = defaultProfileImages("https://piki.s3.ap-northeast-2.amazonaws.com")

        assertEquals("https://piki.s3.ap-northeast-2.amazonaws.com/defaults/user-masked.png", images.masked())
    }

    @Test
    fun `masked 도 publicBaseUrl 끝 슬래시를 무시해 슬래시가 중복되지 않는다`() {
        val images = defaultProfileImages("https://piki.s3.ap-northeast-2.amazonaws.com/")

        assertEquals("https://piki.s3.ap-northeast-2.amazonaws.com/defaults/user-masked.png", images.masked())
    }

    // 두 그림이 지금은 같은 이미지여도 키는 갈라져 있어야 한다 — 의미가 다른 두 상태라, 한쪽만 바꾸고 싶어질 때
    // 파일 교체로 끝나야 하기 때문이다. random() 도 이 값을 뽑아선 안 된다(가려지지 않은 유저가 물음표 프사를 갖는 사고).
    @Test
    fun `masked 는 탈퇴 아바타와 다른 키를 쓰고 random 도 이 값을 뽑지 않는다`() {
        val images = defaultProfileImages("https://piki.s3.ap-northeast-2.amazonaws.com")
        val masked = images.masked()

        val produced = (1..200).map { images.random() }.toSet()

        assertTrue(masked != images.deleted(), "마스킹 아바타가 탈퇴 아바타와 같은 키를 쓰면 한쪽만 교체할 수 없다: $masked")
        assertTrue(produced.none { it == masked }, "random() 이 마스킹 아바타를 뽑았다: $masked")
    }
}

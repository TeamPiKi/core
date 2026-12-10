package com.depromeet.piki.giveaway.domain

import com.depromeet.piki.image.domain.ImageUploadErrorCode
import com.depromeet.piki.image.domain.ImageUploadException
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GiveawayCaptureTest {
    @Test
    fun `발급한 key 는 주인이 같으면 그대로 받아들인다`() {
        val owner = UUID.randomUUID()
        val issued = GiveawayCaptureKey.newFor(owner, "jpg")

        assertEquals(issued, GiveawayCaptureKey.parse(issued.value, owner))
    }

    @Test
    fun `남이 발급받은 key 는 UPLOAD-001 로 거부된다`() {
        val issued = GiveawayCaptureKey.newFor(UUID.randomUUID(), "jpg")

        val e = assertFailsWith<ImageUploadException> { GiveawayCaptureKey.parse(issued.value, UUID.randomUUID()) }

        assertEquals(ImageUploadErrorCode.INVALID_KEY, e.errorCode)
    }

    @Test
    fun `같은 주인의 프로필 이미지 key 는 캡처로 받지 않는다`() {
        val owner = UUID.randomUUID()

        val e = assertFailsWith<ImageUploadException> { GiveawayCaptureKey.parse("profiles/$owner/${UUID.randomUUID()}.jpg", owner) }

        assertEquals(ImageUploadErrorCode.INVALID_KEY, e.errorCode)
    }

    @Test
    fun `캡처는 10MB 까지 받는다`() {
        assertEquals(GiveawayCaptureSize.MAX_BYTES, GiveawayCaptureSize.of(GiveawayCaptureSize.MAX_BYTES).bytes)
    }

    @Test
    fun `10MB 를 1 바이트라도 넘으면 GIVEAWAY-007 로 거부된다`() {
        val e = assertFailsWith<GiveawayException> { GiveawayCaptureSize.of(GiveawayCaptureSize.MAX_BYTES + 1) }

        assertEquals(GiveawayErrorCode.CAPTURE_TOO_LARGE, e.errorCode)
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = [0L, -1L])
    fun `크기를 비우거나 0 이하로 보내면 UPLOAD-004 로 거부된다`(contentLength: Long?) {
        val e = assertFailsWith<ImageUploadException> { GiveawayCaptureSize.of(contentLength) }

        assertEquals(ImageUploadErrorCode.INVALID_SIZE, e.errorCode)
    }
}

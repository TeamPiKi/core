package com.depromeet.piki.admin.config

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

// 서명 키는 크리덴셜이라 toString 에 raw 로 새면 로그·에러에 노출된다. set 여부만 마스킹돼야 한다.
class AdminPropertiesMaskingTest {
    @Test
    fun `toString 은 서명 키 원문을 노출하지 않고 set 여부만 표시한다`() {
        val props = AdminProperties(grantSigningKey = "super-secret-signing-key-value")

        val rendered = props.toString()

        assertFalse(rendered.contains("super-secret-signing-key-value"), "서명 키 원문이 toString 에 노출됨")
        assertContains(rendered, "grantSigningKey=<set>")
    }

    @Test
    fun `서명 키가 비어 있으면 none 으로 표시한다`() {
        val props = AdminProperties(grantSigningKey = "")

        assertContains(props.toString(), "grantSigningKey=<none>")
    }
}

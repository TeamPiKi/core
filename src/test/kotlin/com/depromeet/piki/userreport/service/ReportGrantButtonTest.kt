package com.depromeet.piki.userreport.service

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReportGrantButtonTest {
    @Test
    fun `만든 custom_id 를 그대로 되읽는다`() {
        val reportedId = UUID.randomUUID()

        val argument = ReportGrantButton.customIdOf("prod", reportedId).removePrefix("${ReportGrantButton.PREFIX}:")

        assertEquals(ReportGrantButton.Target("prod", reportedId.toString()), ReportGrantButton.parse(argument))
    }

    @Test
    fun `환경과 대상 둘로 나뉘지 않으면 읽지 않는다`() {
        listOf("", "prod", "prod:a:b").forEach { assertNull(ReportGrantButton.parse(it), it) }
    }
}

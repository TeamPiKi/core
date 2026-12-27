package com.depromeet.piki.admin.announcement

import com.depromeet.piki.notification.service.DeliveryStatus

interface AnnouncementDeliveryRepository {
    fun saveAll(deliveries: List<AnnouncementDelivery>): List<AnnouncementDelivery>

    fun countByAnnouncementIdAndStatus(
        announcementId: Long,
        status: DeliveryStatus,
    ): Long

    fun countByFcmCode(announcementId: Long): List<FcmCodeCount>
}

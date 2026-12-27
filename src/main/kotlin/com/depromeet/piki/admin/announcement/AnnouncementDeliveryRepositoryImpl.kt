package com.depromeet.piki.admin.announcement

import com.depromeet.piki.notification.service.DeliveryStatus
import org.springframework.stereotype.Repository

@Repository
class AnnouncementDeliveryRepositoryImpl(
    private val announcementDeliveryJpaRepository: AnnouncementDeliveryJpaRepository,
) : AnnouncementDeliveryRepository {
    override fun saveAll(deliveries: List<AnnouncementDelivery>): List<AnnouncementDelivery> =
        announcementDeliveryJpaRepository.saveAll(deliveries)

    override fun countByAnnouncementIdAndStatus(
        announcementId: Long,
        status: DeliveryStatus,
    ): Long =
        announcementDeliveryJpaRepository.countByAnnouncementIdAndStatus(announcementId, status)

    override fun countByFcmCode(announcementId: Long): List<FcmCodeCount> =
        announcementDeliveryJpaRepository.countByFcmCode(announcementId)
}

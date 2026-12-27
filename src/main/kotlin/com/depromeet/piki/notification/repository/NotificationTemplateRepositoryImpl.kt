package com.depromeet.piki.notification.repository

import com.depromeet.piki.notification.domain.NotificationTemplateEntity
import com.depromeet.piki.notification.domain.NotificationType
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class NotificationTemplateRepositoryImpl(
    private val notificationTemplateJpaRepository: NotificationTemplateJpaRepository,
) : NotificationTemplateRepository {
    override fun save(template: NotificationTemplateEntity): NotificationTemplateEntity =
        notificationTemplateJpaRepository.save(template)

    override fun findByType(type: NotificationType): NotificationTemplateEntity? =
        notificationTemplateJpaRepository.findByIdOrNull(type)

    override fun findAll(): List<NotificationTemplateEntity> = notificationTemplateJpaRepository.findAll()
}

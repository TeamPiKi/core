package com.depromeet.piki.notification.repository

import com.depromeet.piki.notification.domain.NotificationTemplateEntity
import com.depromeet.piki.notification.domain.NotificationType

interface NotificationTemplateRepository {
    fun save(template: NotificationTemplateEntity): NotificationTemplateEntity

    fun findByType(type: NotificationType): NotificationTemplateEntity?

    fun findAll(): List<NotificationTemplateEntity>
}

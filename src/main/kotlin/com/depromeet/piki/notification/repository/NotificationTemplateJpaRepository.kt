package com.depromeet.piki.notification.repository

import com.depromeet.piki.notification.domain.NotificationTemplateEntity
import com.depromeet.piki.notification.domain.NotificationType
import org.springframework.data.jpa.repository.JpaRepository

// type 이 @Id 라 키 타입이 enum 이다
interface NotificationTemplateJpaRepository : JpaRepository<NotificationTemplateEntity, NotificationType>

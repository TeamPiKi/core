package com.depromeet.piki.admin.audit

import org.springframework.stereotype.Repository

@Repository
class AdminAuditLogRepositoryImpl(
    private val adminAuditLogJpaRepository: AdminAuditLogJpaRepository,
) : AdminAuditLogRepository {
    override fun save(auditLog: AdminAuditLog): AdminAuditLog = adminAuditLogJpaRepository.save(auditLog)
}

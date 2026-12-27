package com.depromeet.piki.admin.audit

interface AdminAuditLogRepository {
    fun save(auditLog: AdminAuditLog): AdminAuditLog
}

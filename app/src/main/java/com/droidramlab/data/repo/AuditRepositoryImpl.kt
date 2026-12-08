package com.droidramlab.data.repo

import com.droidramlab.data.db.AppDatabase
import com.droidramlab.data.db.AuditEventEntity
import com.droidramlab.domain.model.RiskLevel
import com.droidramlab.domain.repo.AuditRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Локальный аудит опасных действий. Ничего не выгружается наружу —
 * только таблица Room + ndjson-файл для экспорта пользователем.
 */
class AuditRepositoryImpl(private val db: AppDatabase) : AuditRepository {

    override suspend fun record(
        action: String,
        target: String,
        risk: RiskLevel,
        detail: String?,
    ) {
        db.auditDao().insert(
            AuditEventEntity(
                id = UUID.randomUUID().toString(),
                ts = System.currentTimeMillis(),
                actor = "USER",
                action = action,
                target = target,
                riskLevel = risk,
                detailJson = detail,
                acknowledged = false,
            ),
        )
    }

    fun observeRecent(limit: Int = 500): Flow<List<AuditEventEntity>> =
        db.auditDao().observeRecent(limit)
}

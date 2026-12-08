package com.droidramlab.domain.repo

import com.droidramlab.domain.model.CapabilityReport
import com.droidramlab.domain.model.Image
import com.droidramlab.domain.model.Instance
import com.droidramlab.domain.model.Snapshot
import kotlinx.coroutines.flow.Flow

interface InstanceRepository {
    fun observeAll(): Flow<List<Instance>>
    suspend fun getById(id: String): Instance?
    suspend fun upsert(instance: Instance)
    suspend fun delete(id: String)
    suspend fun setState(id: String, state: com.droidramlab.domain.model.InstanceState, error: String? = null)
}

interface ImageRepository {
    fun observeAll(): Flow<List<Image>>
    suspend fun getById(id: String): Image?
    suspend fun upsert(image: Image)
    suspend fun delete(id: String)
}

interface SnapshotRepository {
    fun observeForInstance(instanceId: String): Flow<List<Snapshot>>
    suspend fun getById(id: String): Snapshot?
    suspend fun upsert(snapshot: Snapshot)
    suspend fun delete(id: String)
}

interface CapabilityRepository {
    suspend fun report(): CapabilityReport
}

/** Аудит опасных действий: локально, без выгрузки. */
interface AuditRepository {
    suspend fun record(action: String, target: String, risk: com.droidramlab.domain.model.RiskLevel, detail: String? = null)
}

package com.droidramlab.data.repo

import com.droidramlab.data.db.AppDatabase
import com.droidramlab.data.db.InstanceEntity
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.domain.model.Instance
import com.droidramlab.domain.repo.InstanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private fun InstanceEntity.toDomain() = Instance(
    id = id, name = name, apiLevel = apiLevel, abi = abi, ramMb = ramMb,
    cpuCores = cpuCores, dpi = dpi, resolution = resolution, diskSizeMb = diskSizeMb,
    imageId = imageId, imageType = imageType, storageMode = storageMode,
    state = state, networkMode = networkMode, isolation = isolation,
    createdAt = createdAt, lastError = lastError,
)

private fun Instance.toEntity() = InstanceEntity(
    id = id, name = name, apiLevel = apiLevel, abi = abi, ramMb = ramMb,
    cpuCores = cpuCores, dpi = dpi, resolution = resolution, diskSizeMb = diskSizeMb,
    imageId = imageId, imageType = imageType, storageMode = storageMode,
    state = state, networkMode = networkMode, isolation = isolation,
    createdAt = createdAt, lastError = lastError,
)

class InstanceRepositoryImpl(private val db: AppDatabase) : InstanceRepository {
    override fun observeAll(): Flow<List<Instance>> =
        db.instanceDao().observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: String): Instance? =
        db.instanceDao().getById(id)?.toDomain()

    override suspend fun upsert(instance: Instance) =
        db.instanceDao().upsert(instance.toEntity())

    override suspend fun delete(id: String) = db.instanceDao().delete(id)

    override suspend fun setState(id: String, state: InstanceState, error: String?) =
        db.instanceDao().setState(id, state, error)
}

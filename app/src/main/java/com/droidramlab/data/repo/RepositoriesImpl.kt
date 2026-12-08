package com.droidramlab.data.repo

import com.droidramlab.data.db.AppDatabase
import com.droidramlab.data.db.ImageEntity
import com.droidramlab.data.db.SnapshotEntity
import com.droidramlab.domain.model.Image
import com.droidramlab.domain.model.Snapshot
import com.droidramlab.domain.repo.ImageRepository
import com.droidramlab.domain.repo.SnapshotRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private fun ImageEntity.toDomain() = Image(
    id, kind, path, sha256, sizeBytes, source, validationStatus, validationError, importedAt,
)

private fun Image.toEntity() = ImageEntity(
    id, kind, path, sha256, sizeBytes, source, validationStatus, validationError, importedAt,
)

class ImageRepositoryImpl(private val db: AppDatabase) : ImageRepository {
    override fun observeAll(): Flow<List<Image>> =
        db.imageDao().observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: String): Image? =
        db.imageDao().getById(id)?.toDomain()

    override suspend fun upsert(image: Image) = db.imageDao().upsert(image.toEntity())

    override suspend fun delete(id: String) = db.imageDao().delete(id)
}

private fun SnapshotEntity.toDomain() = Snapshot(
    id, instanceId, kind, path, sizeBytes, parentSnapshotId, createdAt, note,
)

private fun Snapshot.toEntity() = SnapshotEntity(
    id, instanceId, kind, path, sizeBytes, parentSnapshotId, createdAt, note,
)

class SnapshotRepositoryImpl(private val db: AppDatabase) : SnapshotRepository {
    override fun observeForInstance(instanceId: String): Flow<List<Snapshot>> =
        db.snapshotDao().observeForInstance(instanceId).map { list -> list.map { it.toDomain() } }

    override suspend fun getById(id: String): Snapshot? =
        db.snapshotDao().getById(id)?.toDomain()

    override suspend fun upsert(snapshot: Snapshot) = db.snapshotDao().upsert(snapshot.toEntity())

    override suspend fun delete(id: String) = db.snapshotDao().delete(id)
}

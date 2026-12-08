package com.droidramlab.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InstanceDao {
    @Query("SELECT * FROM instance ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<InstanceEntity>>

    @Query("SELECT * FROM instance WHERE id = :id")
    suspend fun getById(id: String): InstanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InstanceEntity)

    @Query("DELETE FROM instance WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE instance SET state = :state, lastError = :error WHERE id = :id")
    suspend fun setState(id: String, state: com.droidramlab.domain.model.InstanceState, error: String?)
}

@Dao
interface ImageDao {
    @Query("SELECT * FROM image ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<ImageEntity>>

    @Query("SELECT * FROM image WHERE id = :id")
    suspend fun getById(id: String): ImageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ImageEntity)

    @Query("DELETE FROM image WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM snapshot WHERE instanceId = :instanceId ORDER BY createdAt DESC")
    fun observeForInstance(instanceId: String): Flow<List<SnapshotEntity>>

    @Query("SELECT * FROM snapshot WHERE id = :id")
    suspend fun getById(id: String): SnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SnapshotEntity)

    @Query("DELETE FROM snapshot WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface AuditDao {
    @Insert
    suspend fun insert(entity: AuditEventEntity)

    @Query("SELECT * FROM auditEvent ORDER BY ts DESC LIMIT :limit")
    fun observeRecent(limit: Int = 500): Flow<List<AuditEventEntity>>
}

@Dao
interface CapabilityDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<DeviceCapabilityEntity>)

    @Query("SELECT * FROM deviceCapability")
    suspend fun getAll(): List<DeviceCapabilityEntity>
}

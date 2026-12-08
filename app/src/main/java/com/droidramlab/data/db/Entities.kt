package com.droidramlab.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.droidramlab.domain.model.BootMode
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.domain.model.ImageKind
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.domain.model.NetworkMode
import com.droidramlab.domain.model.RiskLevel
import com.droidramlab.domain.model.SnapshotKind
import com.droidramlab.domain.model.StorageMode
import com.droidramlab.domain.model.ValidationStatus

/** Room-сущности. Схема: docs/DATA_MODEL.md */

@Entity(tableName = "instance")
data class InstanceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val apiLevel: Int,
    val abi: String,
    val ramMb: Int,
    val cpuCores: Int,
    val dpi: Int,
    val resolution: String,
    val diskSizeMb: Int,
    val imageId: String?,
    val imageType: ImageKind?,
    val storageMode: StorageMode,
    val state: InstanceState,
    val networkMode: NetworkMode,
    val isolation: Boolean,
    val createdAt: Long,
    val lastError: String?,
)

@Entity(
    tableName = "image",
    indices = [Index("sha256")],
)
data class ImageEntity(
    @PrimaryKey val id: String,
    val kind: ImageKind,
    val path: String,
    val sha256: String?,
    val sizeBytes: Long,
    val source: String,
    val validationStatus: ValidationStatus,
    val validationError: String?,
    val importedAt: Long,
)

@Entity(
    tableName = "snapshot",
    foreignKeys = [
        ForeignKey(
            entity = InstanceEntity::class,
            parentColumns = ["id"],
            childColumns = ["instanceId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("instanceId")],
)
data class SnapshotEntity(
    @PrimaryKey val id: String,
    val instanceId: String,
    val kind: SnapshotKind,
    val path: String,
    val sizeBytes: Long,
    val parentSnapshotId: String?,
    val createdAt: Long,
    val note: String?,
)

@Entity(
    tableName = "bootProfile",
    foreignKeys = [
        ForeignKey(
            entity = InstanceEntity::class,
            parentColumns = ["id"],
            childColumns = ["instanceId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("instanceId")],
)
data class BootProfileEntity(
    @PrimaryKey val id: String,
    val instanceId: String,
    val mode: BootMode,
    val kernelArgs: String?,
    val firmwarePath: String?,
    val lastBootedAt: Long?,
)

@Entity(
    tableName = "fileOperation",
    indices = [Index("instanceId")],
)
data class FileOperationEntity(
    @PrimaryKey val id: String,
    val instanceId: String,
    val opType: String,
    val path: String,
    val targetPath: String?,
    val status: String,
    val confirmed: Boolean,
    val snapshotIdBefore: String?,
    val createdAt: Long,
)

@Entity(tableName = "auditEvent")
data class AuditEventEntity(
    @PrimaryKey val id: String,
    val ts: Long,
    val actor: String,
    val action: String,
    val target: String,
    val riskLevel: RiskLevel,
    val detailJson: String?,
    val acknowledged: Boolean,
)

@Entity(tableName = "deviceCapability")
data class DeviceCapabilityEntity(
    @PrimaryKey val key: String,
    val level: CapabilityLevel,
    val reason: String,
    val detail: String?,
    val checkedAt: Long,
)

@Entity(tableName = "scenarioRun")
data class ScenarioRunEntity(
    @PrimaryKey val id: String,
    val name: String,
    val stepsJson: String,
    val schedule: String?,
    val lastRunAt: Long?,
    val lastStatus: String?,
)

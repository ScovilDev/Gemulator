package com.droidramlab.domain.model

/**
 * Доменные модели. Не зависят ни от Room, ни от Compose.
 * Схема: docs/DATA_MODEL.md
 */

enum class InstanceState { CREATED, BOOTING, RUNNING, PAUSED, STOPPED, ERROR }

/** RAM — данные исчезают при stop (если нет снимка). HYBRID — autosnapshot при stop. */
enum class StorageMode { RAM, PERSISTENT, HYBRID }

enum class BootMode { NORMAL, RECOVERY, FASTBOOT, DOWNLOAD }

enum class NetworkMode { NAT, OFF }

enum class ImageKind { ROM_ZIP, RAW_IMG, QCOW2, SPARSE, CLONED_SYSTEM }

enum class ValidationStatus { PENDING, OK, FAILED }

enum class SnapshotKind { RAM, DISK, BOTH }

enum class RiskLevel { LOW, HIGH }

/**
 * Уровень доступности функции — главная честная абстракция продукта.
 * A = READY, B = REQUIRES_*, C = GUIDE_ONLY.
 */
enum class CapabilityLevel {
    READY,             // [A] доступно без root
    REQUIRES_ROOT,     // [B]
    REQUIRES_ADB,      // [B] ADB / Shizuku
    REQUIRES_AVF,      // [B] AVF/KVM
    GUIDE_ONLY,        // [C] только пошаговый гид / симуляция UI
    UNAVAILABLE,       // не поддерживается на этом устройстве вообще
}

data class DeviceCapability(
    val key: String,
    val level: CapabilityLevel,
    val reason: String,          // «почему» — показывается в отчёте
    val detail: String? = null,
)

data class Instance(
    val id: String,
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
    val state: InstanceState = InstanceState.CREATED,
    val networkMode: NetworkMode = NetworkMode.NAT,
    val isolation: Boolean = true,          // по умолчанию гость изолирован
    val createdAt: Long = System.currentTimeMillis(),
    /** Последняя техническая причина ERROR — показывается пользователю, не прячем */
    val lastError: String? = null,
)

data class Image(
    val id: String,
    val kind: ImageKind,
    val path: String,
    val sha256: String?,
    val sizeBytes: Long,
    val source: String,                     // "user-pick" / "clone-device" / ...
    val validationStatus: ValidationStatus = ValidationStatus.PENDING,
    val validationError: String? = null,
    val importedAt: Long = System.currentTimeMillis(),
)

data class Snapshot(
    val id: String,
    val instanceId: String,
    val kind: SnapshotKind,
    val path: String,
    val sizeBytes: Long,
    val parentSnapshotId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val note: String? = null,
)

data class BootProfile(
    val id: String,
    val instanceId: String,
    val mode: BootMode,
    val kernelArgs: String? = null,
    val firmwarePath: String? = null,
    val lastBootedAt: Long? = null,
)

data class FileOperation(
    val id: String,
    val instanceId: String,
    val opType: String,                     // COPY/MOVE/DELETE/RENAME/MKDIR/CHMOD
    val path: String,
    val targetPath: String? = null,
    val confirmed: Boolean = false,
    val snapshotIdBefore: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

data class AuditEvent(
    val id: String,
    val ts: Long = System.currentTimeMillis(),
    val actor: String = "USER",
    val action: String,
    val target: String,
    val riskLevel: RiskLevel,
    val detailJson: String? = null,
    val acknowledged: Boolean = false,
)

/** Отчёт совместимости для экрана «Почему функция недоступна» */
data class CapabilityReport(
    val capabilities: List<DeviceCapability>,
    val freeRamBytes: Long,
    val totalRamBytes: Long,
    val abi: String,
) {
    fun levelOf(key: String): CapabilityLevel =
        capabilities.firstOrNull { it.key == key }?.level ?: CapabilityLevel.UNAVAILABLE

    fun reasonOf(key: String): String =
        capabilities.firstOrNull { it.key == key }?.reason ?: "Не проверено"
}

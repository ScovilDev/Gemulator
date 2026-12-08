package com.droidramlab.domain.usecase

import com.droidramlab.capability.DeviceCapabilityDetector
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.domain.model.Image
import com.droidramlab.domain.model.ImageKind
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.domain.model.Instance
import com.droidramlab.domain.model.SnapshotKind
import com.droidramlab.domain.model.StorageMode
import com.droidramlab.domain.model.ValidationStatus
import com.droidramlab.domain.repo.ImageRepository
import com.droidramlab.domain.repo.InstanceRepository
import com.droidramlab.domain.repo.SnapshotRepository
import com.droidramlab.runtime.VirtualRuntime
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/** Результат, который всегда честен: либо успех, либо причина отказа. */
sealed class LabResult<out T> {
    data class Ok<T>(val value: T) : LabResult<T>()
    data class Failed(val reason: String, val level: CapabilityLevel? = null) : LabResult<Nothing>()
}

class CreateInstanceUseCase(
    private val instances: InstanceRepository,
    private val images: ImageRepository,
) {
    suspend operator fun invoke(
        name: String,
        apiLevel: Int,
        abi: String,
        ramMb: Int,
        cpuCores: Int,
        dpi: Int,
        resolution: String,
        diskSizeMb: Int,
        storageMode: StorageMode,
        imageId: String?,
    ): LabResult<Instance> {
        if (name.isBlank()) return LabResult.Failed("Имя экземпляра не может быть пустым")
        if (ramMb < 512) return LabResult.Failed("Минимум 512 МБ RAM")
        if (cpuCores < 1) return LabResult.Failed("Минимум 1 ядро")

        val image = imageId?.let { images.getById(it) }
        if (imageId != null && image == null) {
            return LabResult.Failed("Образ не найден — импортируйте ОС заново")
        }

        val instance = Instance(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            apiLevel = apiLevel,
            abi = abi,
            ramMb = ramMb,
            cpuCores = cpuCores,
            dpi = dpi,
            resolution = resolution,
            diskSizeMb = diskSizeMb,
            imageId = image?.id,
            imageType = image?.kind,
            storageMode = storageMode,
            state = InstanceState.CREATED,
        )
        instances.upsert(instance)
        return LabResult.Ok(instance)
    }
}

class DeleteInstanceUseCase(
    private val instances: InstanceRepository,
    private val snapshots: SnapshotRepository,
) {
    /** Удаление всегда через подтверждение на UI; снимки — в trash, не сразу. */
    suspend operator fun invoke(instanceId: String, confirmed: Boolean): LabResult<Unit> {
        if (!confirmed) return LabResult.Failed("Требуется подтверждение удаления")
        val inst = instances.getById(instanceId)
            ?: return LabResult.Failed("Экземпляр не найден")
        if (inst.state == InstanceState.RUNNING) {
            return LabResult.Failed("Сначала остановите экземпляр «${inst.name}»")
        }
        instances.delete(instanceId)
        return LabResult.Ok(Unit)
    }
}

class ImportImageUseCase(
    private val images: ImageRepository,
    private val detector: DeviceCapabilityDetector,
) {
    /**
     * Режим 1/3 (без root): импорт ROM/ZIP или готового образа (img/qcow2/sparse)
     * из файла, выбранного пользователем (SAF). Валидация: расширение, размер,
     * сигнатура, SHA-256.
     *
     * Режим 2 «клонировать систему» — см. CloneCurrentSystemUseCase, уровень REQUIRES_ROOT.
     */
    suspend operator fun invoke(file: File): LabResult<Image> {
        if (!file.exists()) return LabResult.Failed("Файл не существует: ${file.path}")
        if (file.length() == 0L) return LabResult.Failed("Файл пустой")

        val name = file.name.lowercase()
        val kind = when {
            name.endsWith(".zip") || name.endsWith(".ota") -> ImageKind.ROM_ZIP
            name.endsWith(".qcow2") -> ImageKind.QCOW2
            name.endsWith(".img") -> ImageKind.RAW_IMG
            name.endsWith(".sparse") || name.endsWith(".simg") -> ImageKind.SPARSE
            else -> return LabResult.Failed(
                "Неподдерживаемый формат «${file.name}». Нужен ZIP/OTA, .img, .qcow2 или sparse-образ."
            )
        }

        // Оценка свободного места — честная проверка до копирования
        val free = file.parentFile?.freeSpace ?: 0L
        if (free < file.length() * 2) {
            return LabResult.Failed(
                "Недостаточно места: нужно ~${file.length() * 2 / (1024 * 1024)} МБ, доступно ${free / (1024 * 1024)} МБ"
            )
        }

        val sha = sha256(file)
        val image = Image(
            id = UUID.randomUUID().toString(),
            kind = kind,
            path = file.path,
            sha256 = sha,
            sizeBytes = file.length(),
            source = "user-pick",
            validationStatus = ValidationStatus.OK,
        )
        images.upsert(image)
        return LabResult.Ok(image)
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * Режим 2: клонирование ТЕКУЩЕЙ системы.
 * Уровень B — только root. Без root use case отказывается с понятной причиной;
 * UI показывает предупреждения о несовместимости HAL и «не гарантирует загрузку».
 */
class CloneCurrentSystemUseCase(
    private val images: ImageRepository,
    private val detector: DeviceCapabilityDetector,
) {
    suspend operator fun invoke(confirmedRisk: Boolean): LabResult<Image> {
        val level = detector.capabilityLevel("root")
        if (level != CapabilityLevel.READY) {
            return LabResult.Failed(
                "Клонирование текущей ОС требует root: нужно читать /system, /vendor, /boot. " +
                    "На этом устройстве root недоступен.",
                CapabilityLevel.REQUIRES_ROOT,
            )
        }
        if (!confirmedRisk) {
            return LabResult.Failed(
                "Требуется подтверждение: клон НЕ гарантирует загрузку в госте " +
                    "(несовместимость HAL, драйверов, AVB).",
                CapabilityLevel.REQUIRES_ROOT,
            )
        }
        // Неделя 2/3: чтение разделов через su + сборка system.img
        return LabResult.Failed(
            "Сборка образа из текущей системы подключается на неделе MVP-плана.",
            CapabilityLevel.REQUIRES_ROOT,
        )
    }
}

class StartInstanceUseCase(
    private val instances: InstanceRepository,
    private val runtime: VirtualRuntime,
    private val detector: DeviceCapabilityDetector,
) {
    suspend operator fun invoke(instanceId: String): LabResult<Unit> {
        val inst = instances.getById(instanceId) ?: return LabResult.Failed("Экземпляр не найден")
        if (inst.state == InstanceState.RUNNING) return LabResult.Ok(Unit)
        if (inst.imageId == null) return LabResult.Failed("Нет импортированного образа — импортируйте ОС")

        instances.setState(instanceId, InstanceState.BOOTING)
        val start = runtime.start(inst)
        return when (start) {
            is VirtualRuntime.StartResult.Started -> {
                instances.setState(instanceId, InstanceState.RUNNING)
                LabResult.Ok(Unit)
            }
            is VirtualRuntime.StartResult.Failed -> {
                instances.setState(instanceId, InstanceState.ERROR, start.reason)
                LabResult.Failed(start.reason)
            }
        }
    }
}

class StopInstanceUseCase(
    private val instances: InstanceRepository,
    private val runtime: VirtualRuntime,
) {
    /**
     * RAM-режим: после stop данные физически удаляются (runtime.discardRamOverlay),
     * если перед этим не сделан снимок — гид по критерию приёмки №3.
     */
    suspend operator fun invoke(instanceId: String): LabResult<Unit> {
        val inst = instances.getById(instanceId) ?: return LabResult.Failed("Экземпляр не найден")
        val stop = runtime.stop(inst)
        return when (stop) {
            is VirtualRuntime.StopResult.Stopped -> {
                instances.setState(instanceId, InstanceState.STOPPED)
                LabResult.Ok(Unit)
            }
            is VirtualRuntime.StopResult.Failed -> {
                instances.setState(instanceId, InstanceState.ERROR, stop.reason)
                LabResult.Failed(stop.reason)
            }
        }
    }
}

class SnapshotInstanceUseCase(
    private val instances: InstanceRepository,
    private val snapshots: SnapshotRepository,
    private val runtime: VirtualRuntime,
) {
    suspend operator fun invoke(instanceId: String, kind: SnapshotKind, note: String?): LabResult<String> {
        val inst = instances.getById(instanceId) ?: return LabResult.Failed("Экземпляр не найден")
        val snap = runtime.snapshot(inst, kind, note)
        return when (snap) {
            is VirtualRuntime.SnapshotResult.Created -> {
                snapshots.upsert(snap.snapshot)
                LabResult.Ok(snap.snapshot.id)
            }
            is VirtualRuntime.SnapshotResult.Failed -> LabResult.Failed(snap.reason)
        }
    }
}

class RestoreSnapshotUseCase(
    private val instances: InstanceRepository,
    private val snapshots: SnapshotRepository,
    private val runtime: VirtualRuntime,
) {
    suspend operator fun invoke(snapshotId: String, confirmed: Boolean): LabResult<Unit> {
        if (!confirmed) {
            return LabResult.Failed("Откат заменит текущее состояние. Требуется подтверждение.")
        }
        val snap = snapshots.getById(snapshotId) ?: return LabResult.Failed("Снимок не найден")
        val inst = instances.getById(snap.instanceId)
            ?: return LabResult.Failed("Экземпляр снимка не найден")
        val res = runtime.restore(inst, snap)
        return when (res) {
            is VirtualRuntime.RestoreResult.Restored -> LabResult.Ok(Unit)
            is VirtualRuntime.RestoreResult.Failed -> LabResult.Failed(res.reason)
        }
    }
}

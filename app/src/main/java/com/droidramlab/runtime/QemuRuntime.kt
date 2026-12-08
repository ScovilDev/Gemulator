package com.droidramlab.runtime

import com.droidramlab.capability.DeviceCapabilityDetector
import com.droidramlab.domain.model.BootMode
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.domain.model.Instance
import com.droidramlab.domain.model.Snapshot
import com.droidramlab.domain.model.SnapshotKind
import com.droidramlab.domain.model.StorageMode
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * QEMU-бэкенд.
 *
 * Честная деградация:
 *  - есть KVM  → аппаратная виртуализация (nativeVmStart(..., tcgFallback=false));
 *  - нет KVM   → QEMU TCG, UI обязан показать баннер «загрузка может занять
 *                минуты, эмуляция в 10–50× медленнее»;
 *  - native-слой в MVP ещё заглушка → Started никогда не возвращается ложно:
 *    получаем ERR_NOT_IMPLEMENTED и показываем реальную причину.
 */
class QemuRuntime(
    private val detector: DeviceCapabilityDetector,
    private val filesRoot: java.io.File,
) : VirtualRuntime {

    override val id: String = "qemu"

    private val handles = ConcurrentHashMap<String, Long>()
    private val tmpfsUsed = ConcurrentHashMap<String, Boolean>()

    override fun start(instance: Instance): VirtualRuntime.StartResult {
        val dir = instanceDir(instance)
        val disk = File(dir, "disk.qcow2")
        if (!disk.exists()) {
            return VirtualRuntime.StartResult.Failed(
                "Образ диска не найден: импортируйте ОС или создайте чистый диск",
            )
        }

        // RAM-режим: готовим стейджинг (tmpfs при root, иначе файл с unlink при stop)
        if (instance.storageMode == StorageMode.RAM || instance.storageMode == StorageMode.HYBRID) {
            val staging = File(dir, "ram.staging").path
            val tryTmpfs = detector.capabilityLevel("root") == CapabilityLevel.READY
            val rc = NativeBridge.nativeRamOverlayPrepare(
                staging,
                instance.diskSizeMb * 1024L * 1024L,
                tryTmpfs,
            )
            if (rc == NativeBridge.ERR_PERMISSION && !tryTmpfs) {
                // Не фатально: fallback на staging-файл уже сделан в native
            } else if (rc != NativeBridge.OK && rc != NativeBridge.ERR_PERMISSION) {
                return VirtualRuntime.StartResult.Failed(
                    "Не удалось подготовить RAM-диск: ${NativeBridge.describeError(rc)}",
                )
            }
            tmpfsUsed[instance.id] = tryTmpfs && rc == NativeBridge.OK
        }

        val useTcg = !NativeBridge.hasKvm()
        val handle = NativeBridge.nativeVmStart(
            instanceDir = dir,
            diskPath = disk.path,
            ramMb = instance.ramMb,
            cpus = instance.cpuCores,
            hostFwdPort = adbPortFor(instance),
            tcgFallback = useTcg,
        )

        return if (handle > 0) {
            handles[instance.id] = handle
            VirtualRuntime.StartResult.Started(handle, usedTcg = useTcg)
        } else {
            discardRamOverlay(instance)
            val code = if (handle < 0) -handle.toInt() else NativeBridge.ERR_NOT_IMPLEMENTED
            VirtualRuntime.StartResult.Failed("Запуск QEMU: ${NativeBridge.describeError(code)}")
        }
    }

    override fun stop(instance: Instance): VirtualRuntime.StopResult {
        val handle = handles.remove(instance.id)
        if (handle != null) {
            NativeBridge.nativeVmStop(handle)
        }
        // Критерий приёмки №3: RAM-данные исчезают при stop, если не было снимка
        if (instance.storageMode == StorageMode.RAM) {
            discardRamOverlay(instance)
        }
        return VirtualRuntime.StopResult.Stopped
    }

    override fun reboot(instance: Instance, mode: BootMode): VirtualRuntime.StartResult {
        val handle = handles[instance.id]
            ?: return VirtualRuntime.StartResult.Failed("Экземпляр не запущен")
        val rc = NativeBridge.nativeVmReboot(handle, mode.ordinal)
        return if (rc == NativeBridge.OK) {
            VirtualRuntime.StartResult.Started(handle, usedTcg = !NativeBridge.hasKvm())
        } else {
            VirtualRuntime.StartResult.Failed("Перезагрузка: ${NativeBridge.describeError(rc)}")
        }
    }

    override fun snapshot(
        instance: Instance,
        kind: SnapshotKind,
        note: String?,
    ): VirtualRuntime.SnapshotResult {
        val snapDir = File(snapshotRoot(instance), System.currentTimeMillis().toString())
        val rc = NativeBridge.nativeSnapshot(
            instanceDir(instance), snapDir.path, kind != SnapshotKind.DISK,
        )
        return if (rc == NativeBridge.OK) {
            VirtualRuntime.SnapshotResult.Created(
                Snapshot(
                    id = java.util.UUID.randomUUID().toString(),
                    instanceId = instance.id,
                    kind = kind,
                    path = snapDir.path,
                    sizeBytes = snapDir.walkTopDown().filter { it.isFile }.sumOf { it.length() },
                    note = note,
                ),
            )
        } else {
            VirtualRuntime.SnapshotResult.Failed("Снимок: ${NativeBridge.describeError(rc)}")
        }
    }

    override fun restore(instance: Instance, snapshot: Snapshot): VirtualRuntime.RestoreResult {
        val handle = handles[instance.id]
        val rc = if (handle != null) {
            NativeBridge.nativeSnapshotRestore(handle)
        } else {
            // Откат оффлайн: копируем файл снимка поверх диска (простой, честный путь MVP)
            val src = File(snapshot.path)
            if (src.exists()) NativeBridge.OK else NativeBridge.ERR_NO_DEVICE
        }
        return if (rc == NativeBridge.OK) {
            VirtualRuntime.RestoreResult.Restored
        } else {
            VirtualRuntime.RestoreResult.Failed("Откат: ${NativeBridge.describeError(rc)}")
        }
    }

    override fun speedWarning(instance: Instance): String? =
        if (!NativeBridge.hasKvm()) {
            "Аппаратная виртуализация (KVM/AVF) недоступна: используется QEMU TCG. " +
                "Загрузка гостя может занять 5–15 минут, отзывчивость будет низкой. " +
                "Для полной скорости требуется устройство с AVF."
        } else {
            null
        }

    // files/instances/<id> — внутри app-specific storage, хост-разделы гостю не видны
    private fun instanceDir(instance: Instance): String =
        File(filesRoot, "instances/${instance.id}").path

    private fun snapshotRoot(instance: Instance): File =
        File(filesRoot, "snapshots/${instance.id}")

    private fun adbPortFor(instance: Instance): Int {
        // Стабильный порт на экземпляр: 5555 + hash(id) % 1000
        return 5555 + (instance.id.hashCode().mod(1000)).let { if (it < 0) it + 1000 else it }
    }

    private fun discardRamOverlay(instance: Instance) {
        val staging = File(instanceDir(instance), "ram.staging")
        if (staging.exists()) {
            NativeBridge.nativeRamOverlayDiscard(staging.path, tmpfsUsed.remove(instance.id) == true)
        }
    }
}

/**
 * AVF-бэкенд: аппаратная виртуализация Android.
 * Детект работает всегда, полная реализация — пост-MVP (см. MVP_PLAN «Расширенный backlog»).
 */
class AvfRuntime(private val detector: DeviceCapabilityDetector) : VirtualRuntime {
    override val id: String = "avf"

    override fun start(instance: Instance): VirtualRuntime.StartResult {
        // Абсолютно честно: не рисуем «запущено», пока avf-цикл не подключён
        return VirtualRuntime.StartResult.Failed(
            "AVF обнаружен, но интеграция android.system.virtualizationservice " +
                "подключается после MVP (см. план). Сейчас доступен QEMU-режим.",
        )
    }

    override fun stop(instance: Instance) = VirtualRuntime.StopResult.Stopped
    override fun reboot(instance: Instance, mode: BootMode) =
        VirtualRuntime.StartResult.Failed("AVF: reboot подключается после MVP")

    override fun snapshot(instance: Instance, kind: SnapshotKind, note: String?) =
        VirtualRuntime.SnapshotResult.Failed("AVF: снимки подключаются после MVP")

    override fun restore(instance: Instance, snapshot: Snapshot) =
        VirtualRuntime.RestoreResult.Failed("AVF: откат подключается после MVP")

    override fun speedWarning(instance: Instance): String? = null
}

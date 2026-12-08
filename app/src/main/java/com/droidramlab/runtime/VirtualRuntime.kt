package com.droidramlab.runtime

import com.droidramlab.capability.DeviceCapabilityDetector
import com.droidramlab.domain.model.BootMode
import com.droidramlab.domain.model.Instance
import com.droidramlab.domain.model.Snapshot
import com.droidramlab.domain.model.SnapshotKind

/**
 * Абстракция виртуального runtime. UI и Domain знают только этот интерфейс.
 * Реализации: QemuRuntime (всегда, TCG fallback) и AvfRuntime (только при AVF).
 */
interface VirtualRuntime {

    sealed class StartResult {
        data class Started(val handle: Long, val usedTcg: Boolean) : StartResult()
        data class Failed(val reason: String) : StartResult()
    }

    sealed class StopResult {
        data object Stopped : StopResult()
        data class Failed(val reason: String) : StopResult()
    }

    sealed class SnapshotResult {
        data class Created(val snapshot: Snapshot) : SnapshotResult()
        data class Failed(val reason: String) : SnapshotResult()
    }

    sealed class RestoreResult {
        data object Restored : RestoreResult()
        data class Failed(val reason: String) : RestoreResult()
    }

    val id: String

    fun start(instance: Instance): StartResult
    fun stop(instance: Instance): StopResult
    fun reboot(instance: Instance, mode: BootMode): StartResult
    fun snapshot(instance: Instance, kind: SnapshotKind, note: String?): SnapshotResult
    fun restore(instance: Instance, snapshot: Snapshot): RestoreResult

    /** Что видит пользователь на экране запуска — честное описание режима. */
    fun speedWarning(instance: Instance): String?
}

object RuntimeFactory {
    /**
     * AVF при наличии — приоритет; иначе QEMU TCG с честным предупреждением.
     * Нет ни того, ни другого (крайне редкий хост) — всё равно QEMU TCG:
     * программная эмуляция не требует устройства.
     */
    fun create(filesRoot: java.io.File, detector: DeviceCapabilityDetector): VirtualRuntime {
        return if (detector.capabilityLevel("avf") == com.droidramlab.domain.model.CapabilityLevel.READY) {
            AvfRuntime(detector)
        } else {
            QemuRuntime(detector, filesRoot)
        }
    }
}

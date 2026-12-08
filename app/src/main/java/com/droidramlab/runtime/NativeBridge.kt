package com.droidramlab.runtime

/**
 * JNI-мост к нативному модулю (app/src/main/cpp).
 * Коды ошибок совпадают с native_runtime.cpp.
 */
object NativeBridge {
    const val OK = 0
    const val ERR_NOT_IMPLEMENTED = 1
    const val ERR_NO_DEVICE = 2
    const val ERR_PERMISSION = 3
    const val ERR_INVALID_ARG = 4
    const val ERR_IO = 5

    init {
        System.loadLibrary("droidramlab_native")
    }

    // --- возможности (реальные проверки) ---
    external fun nativeHasKvm(): Int
    external fun nativeHasRoot(): Int
    external fun nativeHasAvf(): Int
    external fun nativeFreeRamBytes(): Long
    external fun nativeCpuCores(): Int

    fun hasKvm(): Boolean = nativeHasKvm() == 1
    fun hasRoot(): Boolean = nativeHasRoot() == 1
    fun hasAvf(): Boolean = nativeHasAvf() == 1
    fun freeRamBytes(): Long = nativeFreeRamBytes()
    fun cpuCores(): Int = nativeCpuCores()

    // --- жизненный цикл VM (заглушки до подключения QEMU, неделя 2) ---
    external fun nativeVmStart(
        instanceDir: String,
        diskPath: String,
        ramMb: Int,
        cpus: Int,
        hostFwdPort: Int,
        tcgFallback: Boolean,
    ): Long

    external fun nativeVmStop(handle: Long): Int
    external fun nativeVmReboot(handle: Long, bootMode: Int): Int

    external fun nativeSnapshot(instanceDir: String, snapshotDir: String, ramState: Boolean): Int
    external fun nativeSnapshotRestore(handle: Long): Int

    // --- RAM-режим ---
    external fun nativeRamOverlayPrepare(stagingPath: String, sizeBytes: Long, tryTmpfs: Boolean): Int
    external fun nativeRamOverlayDiscard(stagingPath: String, wasTmpfs: Boolean): Int

    // --- хост-мост: adb reboot (только для устройства пользователя) ---
    external fun nativeAdbReboot(target: String): Int

    fun describeError(code: Int): String = when (code) {
        OK -> "OK"
        ERR_NOT_IMPLEMENTED -> "Модуль ещё не подключён в этой сборке (см. план MVP)"
        ERR_NO_DEVICE -> "Устройство/файл не найден"
        ERR_PERMISSION -> "Недостаточно прав — требуется root"
        ERR_INVALID_ARG -> "Некорректные аргументы"
        ERR_IO -> "Ошибка ввода-вывода"
        else -> "Неизвестная ошибка ($code)"
    }
}

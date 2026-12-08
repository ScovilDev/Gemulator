package com.droidramlab.host

import com.droidramlab.capability.DeviceCapabilityDetector
import com.droidramlab.domain.model.BootMode
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.runtime.NativeBridge

/**
 * Host Bridge — команды ХОСТА (перезагрузка в recovery/fastboot/download).
 *
 * Правила честности:
 *  - есть ADB (wireless) / Shizuku / root → выполняем через nativeAdbReboot
 *    с явным подтверждением и предупреждением о потере данных [B];
 *  - иначе → GUIDE_ONLY [C]: возвращаем пошаговый гид, UI показывает его
 *    вместо фейкового «выполнено».
 *
 * Приложение никогда не прошивает хост и не обходит блокировки.
 */
class HostBridge(private val detector: DeviceCapabilityDetector) {

    sealed class HostAction {
        /** Реально выполнено через ADB/root. */
        data class Executed(val detail: String) : HostAction()
        /** Доступно, но требует подтверждения пользователя (риск потери данных). */
        data class NeedsConfirmation(val warning: String) : HostAction()
        /** [C] Только пошаговый гид — устройство/права не позволяют. */
        data class GuideOnly(val steps: List<String>) : HostAction()
    }

    fun rebootHost(mode: BootMode, userConfirmed: Boolean): HostAction {
        val adbReady = detector.capabilityLevel("adb_tcp") == CapabilityLevel.READY
        val shizukuReady = detector.capabilityLevel("shizuku") == CapabilityLevel.READY
        val rootReady = detector.capabilityLevel("root") == CapabilityLevel.READY

        return when {
            !adbReady && !shizukuReady && !rootReady -> HostAction.GuideOnly(guideFor(mode))

            !userConfirmed -> HostAction.NeedsConfirmation(
                "Перезагрузка хоста в ${label(mode)} прервёт текущую работу и может " +
                    "привести к потере несохранённых данных. Продолжить?",
            )

            else -> {
                val rc = NativeBridge.nativeAdbReboot(cmdFor(mode))
                if (rc == NativeBridge.OK) {
                    HostAction.Executed("Команда «${cmdFor(mode)}» отправлена через " +
                        (if (adbReady) "ADB" else if (shizukuReady) "Shizuku" else "root"))
                } else {
                    // Честно: канал есть, но в этой сборке ещё не реализован
                    HostAction.GuideOnly(
                        listOf(
                            "Канал прав доступен, но команда не выполнена: " +
                                NativeBridge.describeError(rc),
                            "Используйте ручной гид ниже.",
                        ) + guideFor(mode),
                    )
                }
            }
        }
    }

    private fun cmdFor(mode: BootMode) = when (mode) {
        BootMode.NORMAL -> "reboot"
        BootMode.RECOVERY -> "reboot recovery"
        BootMode.FASTBOOT -> "reboot fastboot"
        BootMode.DOWNLOAD -> "reboot download"
    }

    private fun label(mode: BootMode) = when (mode) {
        BootMode.NORMAL -> "Normal boot"
        BootMode.RECOVERY -> "Recovery"
        BootMode.FASTBOOT -> "Fastboot/Bootloader"
        BootMode.DOWNLOAD -> "Download mode"
    }

    /** [C] Универсальный гид; для download — акцент на конкретику производителя. */
    private fun guideFor(mode: BootMode): List<String> = when (mode) {
        BootMode.NORMAL -> listOf(
            "1. Сохраните работу: экземпляры lab будут остановлены.",
            "2. Перезагрузите хост обычным способом (кнопка питания → «Перезагрузка»).",
        )
        BootMode.RECOVERY -> listOf(
            "1. Полностью выключите устройство.",
            "2. Зажмите комбинацию кнопок (для большинства: Power + Volume Up) до логотипа.",
            "3. В recovery используйте громкость для навигации, Power — выбор.",
            "⚠ Recovery-операции (wipe) могут стереть данные — приложение их не выполняет.",
        )
        BootMode.FASTBOOT -> listOf(
            "1. Выключите устройство.",
            "2. Зажмите Power + Volume Down (для большинства) до появления fastboot-экрана.",
            "3. Подключите USB: `fastboot devices` должен увидеть хост.",
            "⚠ Flash-команды приложение не выполняет: работа с bootloader'ом — только осознанно.",
        )
        BootMode.DOWNLOAD -> listOf(
            "Download mode — режим прошивки производителя (например, Samsung Odin).",
            "1. Выключите устройство.",
            "2. Зажмите Volume Up+Down и подключите USB-кабель (для Samsung).",
            "3. Дождитесь предупреждающего экрана и подтвердите вход.",
            "⚠ Приложение НЕ прошивает хост: используйте официальные инструменты производителя.",
            "Загрузка чужих образов и обход защит — вне области продукта.",
        )
    }
}

package com.droidramlab.capability

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.domain.model.CapabilityReport
import com.droidramlab.domain.model.DeviceCapability
import com.droidramlab.runtime.NativeBridge

/**
 * Единственный источник правды «что реально поддерживает ваше устройство».
 * Каждая запись несёт человекочитаемую причину — она показывается в отчёте
 * «почему функция недоступна» (критерий приёмки №7).
 *
 * Уровни: READY(A) / REQUIRES_ROOT(B) / REQUIRES_ADB(B) / REQUIRES_AVF(B) /
 * GUIDE_ONLY(C) / UNAVAILABLE.
 */
class DeviceCapabilityDetector(private val context: Context) {

    @Volatile
    private var cached: CapabilityReport? = null

    fun refresh(): CapabilityReport {
        val report = buildReport()
        cached = report
        return report
    }

    fun report(): CapabilityReport = cached ?: refresh()

    fun capabilityLevel(key: String): CapabilityLevel =
        report().capabilities.firstOrNull { it.key == key }?.level
            ?: CapabilityLevel.UNAVAILABLE

    fun reason(key: String): String =
        report().capabilities.firstOrNull { it.key == key }?.reason ?: "Не проверено"

    private fun buildReport(): CapabilityReport {
        val caps = mutableListOf<DeviceCapability>()

        // --- A/B: KVM / AVF ---------------------------------------------
        val hasKvm = NativeBridge.hasKvm()
        caps += if (hasKvm) {
            DeviceCapability("kvm", CapabilityLevel.READY, "Аппаратная виртуализация доступна (/dev/kvm)")
        } else {
            DeviceCapability(
                "kvm", CapabilityLevel.UNAVAILABLE,
                "/dev/kvm отсутствует или недоступен — аппаратный запуск гостя невозможен",
            )
        }

        val hasAvf = NativeBridge.hasAvf()
        caps += if (hasAvf) {
            DeviceCapability("avf", CapabilityLevel.READY, "Android Virtualization Framework обнаружен")
        } else {
            DeviceCapability(
                "avf", CapabilityLevel.REQUIRES_AVF,
                "AVF не поддерживается этой прошивкой — будет fallback на QEMU TCG (медленно)",
                "Требуется устройство/прошивка с AVF (например, Pixel с Android 15+)",
            )
        }

        caps += DeviceCapability(
            "qemu_tcg", CapabilityLevel.READY,
            "Программная эмуляция (QEMU TCG) работает на любом CPU — но в 10–50 раз медленнее аппаратной",
        )

        // --- B: root ------------------------------------------------------
        val hasRoot = NativeBridge.hasRoot()
        caps += if (hasRoot) {
            DeviceCapability("root", CapabilityLevel.READY, "Найден su — импорт текущей ОС и tmpfs доступны")
        } else {
            DeviceCapability(
                "root", CapabilityLevel.REQUIRES_ROOT,
                "Root не обнаружен: клонирование текущей ОС, mount и reboot хоста недоступны",
            )
        }

        // --- B: ADB / Shizuku --------------------------------------------
        val adbWireless = isAdbWirelessEnabled()
        caps += if (adbWireless) {
            DeviceCapability("adb_tcp", CapabilityLevel.READY, "Беспроводной отладочный ADB включён")
        } else {
            DeviceCapability(
                "adb_tcp", CapabilityLevel.REQUIRES_ADB,
                "ADB не подключён: команда «перезагрузить хост в recovery» станет пошаговым гидом",
                "Включите «Отладка по Wi-Fi» в Настройки → Для разработчиков",
            )
        }
        caps += if (isShizukuInstalled()) {
            DeviceCapability("shizuku", CapabilityLevel.READY, "Shizuku установлен — команды хоста доступны")
        } else {
            DeviceCapability(
                "shizuku", CapabilityLevel.REQUIRES_ADB,
                "Shizuku не установлен (опционально) — альтернативный канал команд хоста",
            )
        }

        // --- Память / CPU / ABI ------------------------------------------
        val (free, total) = ramInfo()
        caps += when {
            free < MIN_FREE_RAM_BYTES -> DeviceCapability(
                "free_ram", CapabilityLevel.UNAVAILABLE,
                "Свободной RAM мало (%.0f МБ) — запуск гостя заблокирован до освобождения памяти".format(free / MB),
            )
            free < RECOMMENDED_RAM_BYTES -> DeviceCapability(
                "free_ram", CapabilityLevel.GUIDE_ONLY,
                "Свободно %.0f МБ — запуск возможен только в режиме «экономия»".format(free / MB),
            )
            else -> DeviceCapability(
                "free_ram", CapabilityLevel.READY,
                "Свободно %.0f МБ из %.0f МБ".format(free / MB, total / MB),
            )
        }
        caps += DeviceCapability("abi", CapabilityLevel.READY, "ABI хоста: ${Build.SUPPORTED_ABIS.firstOrNull() ?: Build.SUPPORTED_ABIS.joinToString()}")

        // --- C: гиды (честно) ---------------------------------------------
        caps += DeviceCapability(
            "download_mode_host", CapabilityLevel.GUIDE_ONLY,
            "Download mode — режим прошивки железа хоста: приложение даёт только пошаговый гид",
        )
        caps += DeviceCapability(
            "reboot_host", if (adbWireless || hasRoot) CapabilityLevel.READY else CapabilityLevel.GUIDE_ONLY,
            if (adbWireless || hasRoot)
                "Перезагрузка хоста в recovery/fastboot доступна через ADB/root (с подтверждением)"
            else
                "Нет ADB/root: только инструкция, кнопка-имитация помечена «Только гид»",
        )

        return CapabilityReport(
            capabilities = caps,
            freeRamBytes = free,
            totalRamBytes = total,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
        )
    }

    private fun ramInfo(): Pair<Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem to mi.totalMem
    }

    private fun isAdbWirelessEnabled(): Boolean {
        // Настройка «Отладка по Wi-Fi»: значение settings global adb_wifi_enabled
        return try {
            android.provider.Settings.Global.getInt(
                context.contentResolver, "adb_wifi_enabled", 0,
            ) == 1
        } catch (_: Exception) {
            false
        }
    }

    private fun isShizukuInstalled(): Boolean = try {
        context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
        true
    } catch (_: Exception) {
        false
    }

    companion object {
        private const val MB = 1024.0 * 1024.0
        private const val MIN_FREE_RAM_BYTES = 1536L * 1024 * 1024   // < 1.5 ГБ — стоп
        private const val RECOMMENDED_RAM_BYTES = 3L * 1024 * 1024 * 1024
    }
}

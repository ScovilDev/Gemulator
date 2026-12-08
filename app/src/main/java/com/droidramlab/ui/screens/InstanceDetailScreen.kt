package com.droidramlab.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.droidramlab.domain.model.BootMode
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.domain.model.SnapshotKind
import com.droidramlab.ui.components.ConfirmDangerDialog
import com.droidramlab.ui.components.HonestyBanner
import com.droidramlab.ui.components.LevelBadge
import com.droidramlab.ui.components.StateChip
import com.droidramlab.ui.viewmodel.InstanceDetailViewModel
import com.droidramlab.ui.viewmodel.UiMessage

/**
 * Экран экземпляра: вкладки Boot / Snapshots / actions.
 * Выбор режима загрузки с уровнем честности A/B/C и предупреждением о данных.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstanceDetailScreen(
    vm: InstanceDetailViewModel,
    instanceId: String,
    onFiles: (String) -> Unit,
    onConsole: (String) -> Unit,
    onBack: () -> Unit,
) {
    val instance by vm.instance.collectAsState()
    val snapshots by vm.snapshots.collectAsState()
    val message by vm.message.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var pendingBoot by remember { mutableStateOf<BootMode?>(null) }

    LaunchedEffect(instanceId) { vm.load(instanceId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(instance?.name ?: "Экземпляр") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                },
                actions = {
                    instance?.let {
                        StateChip(it.state)
                        Spacer(Modifier.padding(8.dp))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val inst = instance ?: run {
                Text("Загрузка…")
                return@Column
            }

            Text(
                "API ${inst.apiLevel} · ${inst.abi} · ${inst.ramMb} МБ · " +
                    "${inst.cpuCores} CPU · ${inst.dpi} dpi · ${inst.resolution}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Сеть: ${if (inst.networkMode == com.droidramlab.domain.model.NetworkMode.OFF) "выключена" else "NAT"}" +
                    " · изоляция: ${if (inst.isolation) "включена" else "выключена"}",
                style = MaterialTheme.typography.bodySmall,
            )

            message?.let { UiBanner(it) }

            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Загрузка") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Снимки (${snapshots.size})") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Инструменты") })
            }

            when (tab) {
                0 -> BootTab(
                    onReboot = { mode -> pendingBoot = mode },
                    onFiles = { onFiles(inst.id) },
                    onConsole = { onConsole(inst.id) },
                )
                1 -> SnapshotsTab(snapshots.map { it.id to (it.note ?: it.kind.name) }) { id, _ ->
                    vm.restore(snapshotId = id, confirmed = true)
                }
                2 -> ToolsTab(
                    onStart = { /* через Dashboard */ },
                    onSnapshot = { },
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    pendingBoot?.let { mode ->
        val isHostMode = false // для экземпляра reboot идёт в гость, а не в хост
        ConfirmDangerDialog(
            title = "Перезагрузка в $mode",
            riskExplanation = if (isHostMode)
                "Перезагрузка ХОСТА может прервать работу и привести к потере данных."
            else
                "Незавершённые операции в госте будут прерваны. " +
                    "Несохранённые данные RAM-режима исчезнут.",
            onConfirm = { vm.reboot(mode); pendingBoot = null },
            onDismiss = { pendingBoot = null },
        )
    }
}

@Composable
private fun UiBanner(message: UiMessage) {
    Text(
        message.text,
        color = if (message.isError) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun BootTab(
    onReboot: (BootMode) -> Unit,
    onFiles: () -> Unit,
    onConsole: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Режим загрузки", style = MaterialTheme.typography.titleMedium)

        // [A] Normal — всегда доступен для экземпляра
        ModeRow("Normal boot", "обычная загрузка гостя") {
            onReboot(BootMode.NORMAL)
        }
        HorizontalDivider()
        // [A] Recovery — qemu-профиль
        ModeRow("Recovery", "внутренний recovery гостя (профиль ОС должен его поддерживать)") {
            onReboot(BootMode.RECOVERY)
        }
        HorizontalDivider()
        // [A] Fastboot — fastboot-энтирити гостя
        ModeRow("Fastboot/Bootloader", "bootloader гостя — для fastboot-операций с виртуальным диском") {
            onReboot(BootMode.FASTBOOT)
        }
        HorizontalDivider()
        // [C] Download — гид, честно
        ModeRow(
            "Download mode",
            "режим прошивки конкретных желез (напр. Samsung). Для гостя — только если " +
                "профиль ОС его эмулирует, иначе пошаговый гид; для хоста приложение не выполняет",
            guideOnly = true,
        ) { onReboot(BootMode.DOWNLOAD) }

        HorizontalDivider()
        TextButton(onClick = onFiles) { Text("📁 Файловый менеджер образа") }
        TextButton(onClick = onConsole) { Text("⌨ ADB-консоль") }
    }
}

@Composable
private fun ModeRow(
    title: String,
    subtitle: String,
    guideOnly: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (guideOnly) com.droidramlab.ui.components.LevelBadge(
                    com.droidramlab.domain.model.CapabilityLevel.GUIDE_ONLY,
                )
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
        TextButton(onClick = onClick) { Text("Выбрать") }
    }
}

@Composable
private fun SnapshotsTab(items: List<Pair<String, String>>, onRestore: (String, String) -> Unit) {
    if (items.isEmpty()) {
        HonestyBanner(
            "Снимков нет. В RAM-режиме данные исчезают при остановке — " +
                "сделайте снимок, чтобы пережить stop (критерий №3).",
        )
    }
    items.forEach { (id, label) ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
            TextButton(onClick = { onRestore(id, label) }) { Text("Откат") }
        }
    }
}

@Composable
private fun ToolsTab(onStart: () -> Unit, onSnapshot: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Мониторинг", style = MaterialTheme.typography.titleMedium)
        Text(
            "RAM/CPU/диск/сеть — графики подключаются на неделе 3 MVP; " +
                "лимиты ресурсов применяются из конфигурации экземпляра.",
            style = MaterialTheme.typography.bodySmall,
        )
        HonestyBanner(
            "Режим «экономия»: снижение ядер и разрешения применяется к конфигу гостя " +
                "при следующем запуске.",
        )
    }
}

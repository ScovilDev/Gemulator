package com.droidramlab.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidramlab.domain.model.Instance
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.domain.model.StorageMode
import com.droidramlab.ui.components.HonestyBanner
import com.droidramlab.ui.components.LevelBadge
import com.droidramlab.ui.components.StateChip
import com.droidramlab.ui.theme.LabAmber
import com.droidramlab.ui.viewmodel.DashboardViewModel

/**
 * Dashboard: карточки экземпляров — статус, версия, режим хранения,
 * ресурсы, кнопки Start/Stop/Snapshot/Delete. Критерий приёмки №1.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    onCreate: () -> Unit,
    onImport: () -> Unit,
    onCapabilities: () -> Unit,
    onSettings: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val instances by vm.instances.collectAsState()
    val message by vm.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val caps = vm.capabilities

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it.text) ; vm.clearMessage() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Droid RAM Lab") },
                actions = {
                    IconButton(onClick = onImport) {
                        Icon(Icons.Default.Download, contentDescription = "Импорт ОС")
                    }
                    IconButton(onClick = onCapabilities) {
                        Icon(Icons.Default.Speed, contentDescription = "Возможности устройства")
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Настройки")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreate) {
                Icon(Icons.Default.Add, contentDescription = "Создать экземпляр")
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Честная деградация — видна сразу
            val kvmReady = caps.levelOf("kvm") == com.droidramlab.domain.model.CapabilityLevel.READY
            HonestyBanner(
                if (kvmReady)
                    "Аппаратная виртуализация доступна — гость сможет работать на полной скорости."
                else
                    "KVM/AVF недоступны: запуск идёт через QEMU TCG — загрузка гостя займёт " +
                        "5–15 минут, отзывчивость низкой. Это честное ограничение железа, " +
                        "а не приложения.",
            )

            if (instances.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Пока нет экземпляров", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Создайте первый виртуальный Android или импортируйте ROM/образ.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(instances, key = { it.id }) { inst ->
                        InstanceCard(
                            instance = inst,
                            onOpen = { onOpen(inst.id) },
                            onStart = { vm.start(inst) },
                            onStop = { vm.stop(inst) },
                            onSnapshot = { vm.snapshot(inst) },
                            onDelete = { vm.delete(inst, confirmed = true) },
                        )
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}

@Composable
private fun InstanceCard(
    instance: Instance,
    onOpen: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSnapshot: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(instance.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StateChip(instance.state)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "API ${instance.apiLevel} · ${instance.abi} · " +
                        "${instance.ramMb} МБ · ${instance.cpuCores} CPU",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (instance.storageMode) {
                        StorageMode.RAM -> "RAM-only: данные исчезнут при остановке"
                        StorageMode.PERSISTENT -> "Persistent: диск сохраняется"
                        StorageMode.HYBRID -> "Hybrid: RAM + автоснимок"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = LabAmber,
                )
            }

            if (instance.lastError != null) {
                Text(
                    "Ошибка: ${instance.lastError}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (instance.state) {
                    InstanceState.RUNNING -> {
                        androidx.compose.material3.TextButton(onClick = onStop) { Text("Stop") }
                        androidx.compose.material3.TextButton(onClick = onSnapshot) { Text("Snapshot") }
                    }
                    InstanceState.ERROR, InstanceState.STOPPED, InstanceState.CREATED -> {
                        androidx.compose.material3.TextButton(onClick = onStart) { Text("Start") }
                        androidx.compose.material3.TextButton(onClick = onSnapshot) { Text("Snapshot") }
                    }
                    else -> androidx.compose.material3.TextButton(onClick = {}, enabled = false) { Text("…") }
                }
                Spacer(Modifier.weight(1f))
                androidx.compose.material3.TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

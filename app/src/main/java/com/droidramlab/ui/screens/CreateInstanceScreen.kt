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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.domain.model.StorageMode
import com.droidramlab.ui.components.HonestyBanner
import com.droidramlab.ui.viewmodel.DashboardViewModel

/**
 * Мастер создания экземпляра (один экран с секциями-шагами):
 * Имя → Профиль ОС → Ресурсы → Хранилище → Подтверждение.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateInstanceScreen(
    vm: DashboardViewModel,
    onDone: (String) -> Unit,
    onBack: () -> Unit,
) {
    val images by vm.images.collectAsState()
    val caps = remember { vm.capabilities }

    var name by remember { mutableStateOf("") }
    var apiLevel by remember { mutableFloatStateOf(33f) }
    var abi by remember { mutableStateOf("arm64-v8a") }
    var ramMb by remember { mutableFloatStateOf(2048f) }
    var cpuCores by remember { mutableFloatStateOf(2f) }
    var dpiText by remember { mutableStateOf("420") }
    var storageMode by remember { mutableStateOf(StorageMode.RAM) }
    var selectedImageId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val freeRamGb = caps.freeRamBytes / (1024.0 * 1024 * 1024)
    val ramLimited = caps.levelOf("free_ram") != CapabilityLevel.READY

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Новый экземпляр") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // --- Шаг 1: имя ---
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Имя экземпляра") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // --- Шаг 2: профиль ОС ---
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Профиль ОС (образы — на экране «Импорт ОС»)",
                    style = MaterialTheme.typography.labelLarge,
                )
                if (images.isEmpty()) {
                    HonestyBanner(
                        "Нет импортированных образов. Импортируйте ROM/ZIP или .img, " +
                            "иначе экземпляр создать можно, но запустить — нет.",
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        images.take(3).forEach { img ->
                            FilterChip(
                                selected = selectedImageId == img.id,
                                onClick = { selectedImageId = img.id },
                                label = { Text("${img.kind} · ${img.sizeBytes / (1024 * 1024)} МБ") },
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("API ${apiLevel.toInt()}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = apiLevel,
                        onValueChange = { apiLevel = it },
                        valueRange = 30f..35f,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("arm64-v8a", "x86_64").forEach { a ->
                        FilterChip(selected = abi == a, onClick = { abi = a }, label = { Text(a) })
                    }
                }
            }

            // --- Шаг 3: ресурсы ---
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "RAM: ${ramMb.toInt()} МБ (свободно: %.1f ГБ)".format(freeRamGb),
                    style = MaterialTheme.typography.labelLarge,
                )
                Slider(
                    value = ramMb,
                    onValueChange = { ramMb = it },
                    valueRange = 512f..6144f,
                    steps = 11,
                    enabled = !ramLimited,
                )
                if (ramLimited) {
                    HonestyBanner(caps.reasonOf("free_ram"))
                }
                Text("CPU: ${cpuCores.toInt()} ядра", style = MaterialTheme.typography.labelLarge)
                Slider(value = cpuCores, onValueChange = { cpuCores = it }, valueRange = 1f..4f, steps = 2)
                OutlinedTextField(
                    value = dpiText,
                    onValueChange = { dpiText = it },
                    label = { Text("DPI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // --- Шаг 4: хранилище ---
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Режим хранения", style = MaterialTheme.typography.labelLarge)
                StorageMode.entries.forEach { mode ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = storageMode == mode,
                            onClick = { storageMode = mode },
                            label = { Text(mode.name) },
                        )
                        Text(
                            when (mode) {
                                StorageMode.RAM -> "всё исчезнет при остановке"
                                StorageMode.PERSISTENT -> "диск сохраняется"
                                StorageMode.HYBRID -> "RAM + автоснимок при stop"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            // --- Шаг 5: подтверждение ---
            Button(
                onClick = {
                    creating = true
                    error = null
                    vm.createInstance(
                        name = name,
                        apiLevel = apiLevel.toInt(),
                        abi = abi,
                        ramMb = ramMb.toInt(),
                        cpuCores = cpuCores.toInt(),
                        dpi = dpiText.toIntOrNull() ?: 420,
                        storageMode = storageMode,
                        imageId = selectedImageId,
                    ) { id, err ->
                        creating = false
                        if (id != null) onDone(id) else error = err
                    }
                },
                enabled = !creating && name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (creating) "Создание…" else "Создать экземпляр")
            }

            Text(
                "RAM-режим: содержимое диска удаляется при остановке, " +
                    "если заранее не сделан снимок.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

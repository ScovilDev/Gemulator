package com.droidramlab.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.droidramlab.ui.components.HonestyBanner
import com.droidramlab.ui.viewmodel.ImportViewModel

/**
 * Импорт ОС: ROM/OTA/ZIP и готовые образы (img/qcow2/sparse).
 * Валидация, SHA-256, прогресс, отмена, журнал ошибок (критерий №2).
 * Режим «клонировать текущую систему» — только с root, с предупреждением.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportImageScreen(
    vm: ImportViewModel,
    onBack: () -> Unit,
) {
    val state by vm.state.collectAsState()
    var path by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Импорт ОС") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { vm.reset() }) {
                        Icon(Icons.Default.Refresh, "Сбросить журнал")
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
            Text("Режим 1 — импорт файла (ZIP/OTA/.img/.qcow2/sparse)", style = MaterialTheme.typography.titleMedium)
            Text(
                "Выберите файл через системный picker (SAF) и вставьте путь, " +
                    "либо укажите путь к файлу в общем хранилище.",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text("Путь к файлу образа") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { vm.importFile(path.trim()) },
                enabled = path.isNotBlank() && !state.busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.busy) "Импорт…" else "Импортировать и проверить")
            }

            if (state.busy) {
                LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth())
            }

            // Режим 2 — честно о root
            HonestyBanner(
                "Режим 2 «Клонировать текущую систему» требует root: чтение /system, " +
                    "/vendor, /product, /odm и boot. Клон НЕ гарантирует загрузку в госте " +
                    "(несовместимость HAL, драйверов, AVB). Доступность: см. экран «Возможности».",
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Журнал", style = MaterialTheme.typography.labelLarge)
                    if (state.log.isEmpty()) {
                        Text("Пока пусто", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    } else {
                        state.log.forEach {
                            Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            Text(
                "Валидация: расширение → размер/место → сигнатура формата → SHA-256. " +
                    "При отказе — понятная причина, а не тихий сбой.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
    }
}

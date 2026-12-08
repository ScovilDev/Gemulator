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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.droidramlab.DroidRamLabApp
import com.droidramlab.ui.components.HonestyBanner
import com.droidramlab.ui.components.LevelBadge
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.ui.viewmodel.AppViewModelFactory
import com.droidramlab.ui.viewmodel.ConsoleViewModel

/**
 * ADB-консоль к виртуальному экземпляру: статус подключения, shell,
 * logcat, install, push/pull, порт-форвардинг (критерий №6).
 * Подключение — через hostfwd 127.0.0.1:<port> к гостю.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsoleScreen(
    instanceId: String,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as DroidRamLabApp
    val vm: ConsoleViewModel = viewModel(factory = AppViewModelFactory(app))
    val state by vm.state.collectAsState()
    var command by remember { mutableStateOf("") }
    var instance by remember { mutableStateOf<com.droidramlab.domain.model.Instance?>(null) }

    LaunchedEffect(instanceId) {
        instance = app.instanceRepository.getById(instanceId)
        instance?.let { vm.connect(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ADB-консоль") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                },
                actions = {
                    LevelBadge(
                        if (state.connected) CapabilityLevel.READY else CapabilityLevel.REQUIRES_ADB,
                    )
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
            Text(state.connectionDetail, style = MaterialTheme.typography.bodySmall)

            HonestyBanner(
                "Подключение идёт только к экземпляру ПОЛЬЗОВАТЕЛЯ (localhost). " +
                    "Команды к хосту не выполняются без ADB/Shizuku/root — см. «Возможности».",
            )

            // Быстрые команды
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.runCommand("logcat -d | tail -50") }) { Text("logcat") }
                Button(onClick = { vm.runCommand("pm list packages") }) { Text("packages") }
                Button(onClick = { vm.runCommand("dumpsys battery") }) { Text("battery") }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    state.output.forEach {
                        Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("adb shell…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { vm.runCommand(command); command = "" },
                    enabled = command.isNotBlank(),
                ) {
                    Icon(Icons.Default.PlayArrow, "Выполнить")
                }
            }

            Text(
                "Порт-форвардинг: hostfwd настраивается при запуске гостя; " +
                    "состояние ADB — в статусе подключения выше.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
    }
}

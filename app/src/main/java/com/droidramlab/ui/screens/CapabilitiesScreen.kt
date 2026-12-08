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
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.droidramlab.DroidRamLabApp
import com.droidramlab.ui.components.LevelBadge

/**
 * «Что реально поддерживает ваше устройство» — отчёт DeviceCapabilityDetector.
 * Каждый пункт: уровень + причина (критерий приёмки №7).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapabilitiesScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as DroidRamLabApp
    val report = remember { app.capabilityDetector.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Возможности устройства") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Проверено: %.1f ГБ свободно из %.1f ГБ · ABI %s".format(
                    report.freeRamBytes / (1024.0 * 1024 * 1024),
                    report.totalRamBytes / (1024.0 * 1024 * 1024),
                    report.abi,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Уровни: [A] доступно без root · [B] требует root/ADB/AVF · " +
                    "[C] только пошаговый гид.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )

            report.capabilities.forEach { cap ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(cap.key, style = MaterialTheme.typography.titleSmall)
                            Text(cap.reason, style = MaterialTheme.typography.bodySmall)
                            cap.detail?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        LevelBadge(cap.level)
                    }
                }
            }

            HorizontalDivider()
            Text(
                "Отчёт генерируется локально: ничего не отправляется наружу. " +
                    "Функции вне этой таблицы не обещаются.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            )
        }
    }
}

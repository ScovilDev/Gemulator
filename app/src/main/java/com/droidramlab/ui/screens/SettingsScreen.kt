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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.droidramlab.DroidRamLabApp
import com.droidramlab.ui.components.HonestyBanner
import com.droidramlab.domain.model.RiskLevel

/**
 * Настройки: безопасность, шифрование, сеть, аудит, экспорт/импорт конфигурации,
 * раздел о ограничениях продукта (без скрытого сбора данных).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as DroidRamLabApp
    var encryptImages by remember { mutableStateOf(false) }
    var allowHostCommands by remember { mutableStateOf(false) }
    var showAudit by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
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
            Text("Безопасность", style = MaterialTheme.typography.titleMedium)

            SettingRow(
                title = "Шифровать новые образы",
                subtitle = "AES-256 в файловом слое (MVP). Полное шифрование — Later.",
            ) { encryptImages = it }

            SettingRow(
                title = "Разрешить команды хосту (ADB/Shizuku/root)",
                subtitle = "Перезагрузка хоста в recovery/fastboot/download. " +
                    "Требует подтверждения с предупреждением о потере данных.",
            ) { allowHostCommands = it }

            if (allowHostCommands) {
                HonestyBanner(
                    "Команды хоста выполняются только при подключённом канале прав. " +
                        "Без него — пошаговый гид [C]. Приложение никогда не обходит " +
                        "блокировки и не прошивает чужие устройства.",
                )
            }

            HorizontalDivider()
            Text("Сеть", style = MaterialTheme.typography.titleMedium)
            Text(
                "По умолчанию: NAT + изоляция гостя, проброс портов — явное действие, " +
                    "отключение сети — одним переключателем на карточке экземпляра.",
                style = MaterialTheme.typography.bodySmall,
            )

            HorizontalDivider()
            Text("Аудит", style = MaterialTheme.typography.titleMedium)
            SettingRow(
                title = "Журнал опасных действий",
                subtitle = "Показывать удаления, откаты, команды хосту. Локально, без выгрузки.",
            ) { showAudit = it }

            HorizontalDivider()
            Text("Экспорт / импорт", style = MaterialTheme.typography.titleMedium)
            Text(
                "Конфигурации экземпляров экспортируются в JSON + SHA-256. " +
                    "Отчёт совместимости — на экране «Возможности устройства».",
                style = MaterialTheme.typography.bodySmall,
            )

            HorizontalDivider()
            Text("Об ограничениях", style = MaterialTheme.typography.titleMedium)
            Text(
                "• Нет обхода FRP, DRM и блокировок — никогда.\n" +
                    "• Клонирование текущей ОС — только с root и без гарантий загрузки.\n" +
                    "• QEMU TCG без KVM/AVF — медленно, это честное предупреждение.\n" +
                    "• Скрытый сбор данных отсутствует: все данные остаются на устройстве.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, onCheckedChange: (Boolean) -> Unit) {
    var checked by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
        }
        Switch(checked = checked, onCheckedChange = { checked = it; onCheckedChange(it) })
    }
}

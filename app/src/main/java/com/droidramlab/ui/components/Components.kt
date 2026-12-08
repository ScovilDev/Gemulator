package com.droidramlab.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidramlab.domain.model.CapabilityLevel
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.ui.theme.LabAmber
import com.droidramlab.ui.theme.LabBlue
import com.droidramlab.ui.theme.LabGreen
import com.droidramlab.ui.theme.LabRed

/** Чип статуса экземпляра. */
@Composable
fun StateChip(state: InstanceState) {
    val (label, color) = when (state) {
        InstanceState.CREATED -> "Создан" to LabBlue
        InstanceState.BOOTING -> "Загрузка…" to LabAmber
        InstanceState.RUNNING -> "Работает" to LabGreen
        InstanceState.PAUSED -> "Пауза" to LabAmber
        InstanceState.STOPPED -> "Остановлен" to Color.Gray
        InstanceState.ERROR -> "Ошибка" to LabRed
    }
    Text(
        text = "● $label",
        color = color,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/**
 * Бейдж уровня доступности — честность в UI:
 * [A] Доступно · [B] Требует root/ADB/AVF · [C] Только гид.
 */
@Composable
fun LevelBadge(level: CapabilityLevel) {
    val (label, color) = when (level) {
        CapabilityLevel.READY -> "[A] Доступно" to LabGreen
        CapabilityLevel.REQUIRES_ROOT -> "[B] Требует root" to LabAmber
        CapabilityLevel.REQUIRES_ADB -> "[B] Требует ADB/Shizuku" to LabAmber
        CapabilityLevel.REQUIRES_AVF -> "[B] Требует AVF" to LabAmber
        CapabilityLevel.GUIDE_ONLY -> "[C] Только гид" to LabBlue
        CapabilityLevel.UNAVAILABLE -> "Недоступно" to LabRed
    }
    Text(
        text = label,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Диалог подтверждения опасного действия с объяснением риска. */
@Composable
fun ConfirmDangerDialog(
    title: String,
    riskExplanation: String,
    confirmLabel: String = "Понимаю риск",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(riskExplanation) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = LabRed) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

/** Баннер честной деградации (TCG / нет root / только гид). */
@Composable
fun HonestyBanner(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LabAmber.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("⚠", style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

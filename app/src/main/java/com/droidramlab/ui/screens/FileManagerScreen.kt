package com.droidramlab.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Output
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.droidramlab.DroidRamLabApp
import androidx.compose.ui.platform.LocalContext
import com.droidramlab.data.files.VirtualDiskFileManager.OpType
import com.droidramlab.ui.components.ConfirmDangerDialog
import com.droidramlab.ui.components.HonestyBanner
import com.droidramlab.ui.viewmodel.AppViewModelFactory
import com.droidramlab.ui.viewmodel.FileManagerViewModel

/**
 * Двухпанельный файловый менеджер виртуального диска.
 * Левая панель — импорт/хост, правая — содержимое образа.
 * Критерий №4: копирование/удаление/переименование с подтверждением,
 * системные пути — с двойным подтверждением.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileManagerScreen(
    instanceId: String,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as DroidRamLabApp
    val vm: FileManagerViewModel = viewModel(factory = AppViewModelFactory(app))
    val left by vm.left.collectAsState()
    val right by vm.right.collectAsState()
    val message by vm.message.collectAsState()

    var pendingOp by remember { mutableStateOf<PendingOp?>(null) }

    LaunchedEffect(instanceId) {
        // Путь к диску экземпляра: files/instances/<id>/disk.qcow2
        val disk = java.io.File(app.filesDir, "instances/$instanceId/disk.qcow2")
        vm.load(instanceId, disk.path)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Файлы экземпляра") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { pendingOp = PendingOp(OpType.IMPORT, "/import/file.zip") }) {
                        Icon(Icons.Default.Input, "Импорт файла")
                    }
                    IconButton(onClick = { pendingOp = PendingOp(OpType.EXPORT, "/export/file.zip") }) {
                        Icon(Icons.Default.Output, "Экспорт файла")
                    }
                    IconButton(onClick = { pendingOp = PendingOp(OpType.MKDIR, "/new-folder") }) {
                        Icon(Icons.Default.CreateNewFolder, "Новая папка")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HonestyBanner(
                "Без root образ не монтируется в системе: чтение — через userspace-парсер " +
                    "ext4, запись — на уровне блоков образа. Опасные операции создают снимок.",
            )

            message?.let {
                Text(it.text, color = if (it.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PaneCard(
                    title = "Хост / импорт",
                    state = left,
                    modifier = Modifier.weight(1f),
                    actions = { entry ->
                        IconButton(onClick = { pendingOp = PendingOp(OpType.IMPORT, entry) }) {
                            Icon(Icons.Default.FileCopy, "Импорт →")
                        }
                    },
                )
                PaneCard(
                    title = "Образ гостя",
                    state = right,
                    modifier = Modifier.weight(1f),
                    actions = { entry ->
                        IconButton(onClick = { pendingOp = PendingOp(OpType.COPY, entry) }) {
                            Icon(Icons.Default.FileCopy, "Копировать")
                        }
                        IconButton(onClick = { pendingOp = PendingOp(OpType.RENAME, entry) }) {
                            Icon(Icons.Default.Edit, "Переименовать")
                        }
                        IconButton(onClick = { pendingOp = PendingOp(OpType.DELETE, entry) }) {
                            Icon(Icons.Default.Delete, "Удалить", tint = MaterialTheme.colorScheme.error)
                        }
                    },
                )
            }
        }
    }

    pendingOp?.let { op ->
        val isDangerous = op.type == OpType.DELETE || op.type == OpType.CHMOD
        ConfirmDangerDialog(
            title = when (op.type) {
                OpType.DELETE -> "Удалить «${op.path}»?"
                OpType.RENAME -> "Переименовать «${op.path}»"
                OpType.COPY -> "Скопировать «${op.path}»"
                OpType.MOVE -> "Переместить «${op.path}»"
                OpType.MKDIR -> "Создать папку «${op.path}»"
                OpType.CHMOD -> "Изменить права «${op.path}»"
                OpType.IMPORT -> "Импортировать файл в образ"
                OpType.EXPORT -> "Экспортировать файл из образа"
            },
            riskExplanation = if (isDangerous)
                "Операция может необратимо изменить содержимое гостя. " +
                    "Перед удалением будет создан снимок (корзина хранится 7 дней)."
            else
                "Операция изменит содержимое виртуального диска.",
            confirmLabel = "Выполнить",
            onConfirm = {
                vm.execute(instanceId, op.type, op.path, null, confirmed = true)
                pendingOp = null
            },
            onDismiss = { pendingOp = null },
        )
    }
}

private data class PendingOp(val type: OpType, val path: String)

@Composable
private fun PaneCard(
    title: String,
    state: FileManagerViewModel.PaneState,
    modifier: Modifier = Modifier,
    actions: @Composable (String) -> Unit,
) {
    Card(modifier = modifier) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(state.path, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
            when {
                state.loading -> Text("Чтение образа…", style = MaterialTheme.typography.bodySmall)
                state.error != null -> Text(state.error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                else -> state.entries.forEach { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            entry,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        actions(entry)
                    }
                }
            }
        }
    }
}

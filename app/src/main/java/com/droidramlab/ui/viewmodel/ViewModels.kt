package com.droidramlab.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.droidramlab.DroidRamLabApp
import com.droidramlab.domain.model.CapabilityReport
import com.droidramlab.domain.model.Image
import com.droidramlab.domain.model.Instance
import com.droidramlab.domain.model.InstanceState
import com.droidramlab.domain.model.Snapshot
import com.droidramlab.domain.model.SnapshotKind
import com.droidramlab.domain.model.StorageMode
import com.droidramlab.domain.usecase.LabResult
import com.droidramlab.domain.usecase.SnapshotInstanceUseCase
import com.droidramlab.domain.usecase.StartInstanceUseCase
import com.droidramlab.domain.usecase.StopInstanceUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Одно сообщение для пользователя: результат операции с честной причиной. */
data class UiMessage(val text: String, val isError: Boolean = false)

class DashboardViewModel(private val app: DroidRamLabApp) : ViewModel() {

    val instances: StateFlow<List<Instance>> = app.instanceRepository
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val images: StateFlow<List<Image>> = app.imageRepository
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message

    val capabilities: CapabilityReport get() = app.capabilityDetector.report()

    fun start(instance: Instance) = launchResult("Запуск") {
        when (val r = app.startInstance(instance.id)) {
            is LabResult.Ok -> "«${instance.name}» запущен"
            is LabResult.Failed -> r.reason
        }
    }

    fun stop(instance: Instance) = launchResult("Остановка") {
        when (val r = app.stopInstance(instance.id)) {
            is LabResult.Ok ->
                if (instance.storageMode == StorageMode.RAM)
                    "«${instance.name}» остановлен. RAM-данные удалены (без снимка)."
                else "«${instance.name}» остановлен"
            is LabResult.Failed -> r.reason
        }
    }

    fun delete(instance: Instance, confirmed: Boolean) = launchResult("Удаление") {
        when (val r = app.deleteInstance(instance.id, confirmed)) {
            is LabResult.Ok -> "«${instance.name}» удалён"
            is LabResult.Failed -> r.reason
        }
    }

    fun createInstance(
        name: String,
        apiLevel: Int,
        abi: String,
        ramMb: Int,
        cpuCores: Int,
        dpi: Int,
        storageMode: StorageMode,
        imageId: String?,
        onDone: (id: String?, error: String?) -> Unit,
    ) {
        viewModelScope.launch {
            val r = app.createInstance(
                name = name, apiLevel = apiLevel, abi = abi, ramMb = ramMb,
                cpuCores = cpuCores, dpi = dpi, resolution = "1080x2400",
                diskSizeMb = 4096, storageMode = storageMode, imageId = imageId,
            )
            when (r) {
                is LabResult.Ok -> onDone(r.value.id, null)
                is LabResult.Failed -> onDone(null, r.reason)
            }
        }
    }

    fun snapshot(instance: Instance) = launchResult("Снимок") {
        val kind = if (instance.storageMode == StorageMode.RAM) SnapshotKind.BOTH else SnapshotKind.DISK
        when (val r = SnapshotInstanceUseCase(
            app.instanceRepository, app.snapshotRepository, app.virtualRuntime,
        )(instance.id, kind, null)) {
            is LabResult.Ok -> "Снимок создан"
            is LabResult.Failed -> r.reason
        }
    }

    fun clearMessage() { _message.value = null }

    private fun launchResult(opName: String, block: suspend () -> String) {
        viewModelScope.launch {
            try {
                val text = block()
                _message.value = UiMessage(text, isError = text.contains("error", true) ||
                    text.contains("не ", true) || text.contains("Ошибка") ||
                    text.contains("Требуется") || text.contains("Нет ") ||
                    text.contains("Сначала") || text.contains("Недостаточно"))
            } catch (e: Exception) {
                _message.value = UiMessage("$opName: ${e.message ?: "неизвестная ошибка"}", true)
            }
        }
    }

}

class AppViewModelFactory(private val app: DroidRamLabApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
            DashboardViewModel(app) as T
        modelClass.isAssignableFrom(InstanceDetailViewModel::class.java) ->
            InstanceDetailViewModel(app) as T
        modelClass.isAssignableFrom(ImportViewModel::class.java) ->
            ImportViewModel(app) as T
        modelClass.isAssignableFrom(FileManagerViewModel::class.java) ->
            FileManagerViewModel(app) as T
        modelClass.isAssignableFrom(ConsoleViewModel::class.java) ->
            ConsoleViewModel(app) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: $modelClass")
    }
}

class InstanceDetailViewModel(private val app: DroidRamLabApp) : ViewModel() {

    private val _instanceId = MutableStateFlow<String?>(null)
    private val _instance = MutableStateFlow<Instance?>(null)
    val instance: StateFlow<Instance?> = _instance

    private val _snapshots = MutableStateFlow<List<Snapshot>>(emptyList())
    val snapshots: StateFlow<List<Snapshot>> = _snapshots

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message

    fun load(id: String) {
        _instanceId.value = id
        viewModelScope.launch {
            _instance.value = app.instanceRepository.getById(id)
            app.snapshotRepository.observeForInstance(id).collect { _snapshots.value = it }
        }
    }

    fun reboot(mode: com.droidramlab.domain.model.BootMode) {
        viewModelScope.launch {
            val inst = _instance.value ?: return@launch
            val r = app.virtualRuntime.reboot(inst, mode)
            _message.value = when (r) {
                is com.droidramlab.runtime.VirtualRuntime.StartResult.Started ->
                    UiMessage("Перезагрузка в $mode")
                is com.droidramlab.runtime.VirtualRuntime.StartResult.Failed ->
                    UiMessage(r.reason, isError = true)
            }
        }
    }

    fun restore(snapshotId: String, confirmed: Boolean) {
        viewModelScope.launch {
            val r = com.droidramlab.domain.usecase.RestoreSnapshotUseCase(
                app.instanceRepository, app.snapshotRepository, app.virtualRuntime,
            )(snapshotId, confirmed)
            _message.value = when (r) {
                is LabResult.Ok -> UiMessage("Откат выполнен")
                is LabResult.Failed -> UiMessage(r.reason, isError = true)
            }
        }
    }

    fun clearMessage() { _message.value = null }
}

class ImportViewModel(private val app: DroidRamLabApp) : ViewModel() {

    data class ImportState(
        val busy: Boolean = false,
        val progress: Int = 0,
        val log: List<String> = emptyList(),
    )

    private val _state = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = _state

    fun importFile(path: String) {
        viewModelScope.launch {
            _state.value = ImportState(busy = true, progress = 5, log = listOf("Чтение файла…"))
            val file = java.io.File(path)
            val result = app.importImage(file)
            _state.value = when (result) {
                is LabResult.Ok -> ImportState(
                    busy = false, progress = 100,
                    log = _state.value.log + listOf(
                        "OK: ${result.value.kind}",
                        "SHA-256: ${result.value.sha256?.take(16)}…",
                        "Размер: ${result.value.sizeBytes / (1024 * 1024)} МБ",
                        "Образ добавлен — выберите его при создании экземпляра",
                    ),
                )
                is LabResult.Failed -> ImportState(
                    busy = false, progress = 0,
                    log = _state.value.log + listOf("ОШИБКА: ${result.reason}"),
                )
            }
        }
    }

    fun reset() { _state.value = ImportState() }
}

class FileManagerViewModel(private val app: DroidRamLabApp) : ViewModel() {

    data class PaneState(
        val path: String = "/",
        val entries: List<String> = emptyList(),
        val loading: Boolean = false,
        val error: String? = null,
    )

    private val _left = MutableStateFlow(PaneState())
    val left: StateFlow<PaneState> = _left

    private val _right = MutableStateFlow(PaneState())
    val right: StateFlow<PaneState> = _right

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message

    fun load(instanceId: String, imagePath: String) {
        viewModelScope.launch {
            val manager = com.droidramlab.data.files.VirtualDiskFileManager(app.filesDir)
            _left.value = PaneState(loading = true)
            _right.value = PaneState(loading = true)
            if (!manager.probe(imagePath)) {
                _left.value = PaneState(error = "Образ не распознан как ext4 (probe failed)")
                _right.value = _left.value
                return@launch
            }
            // Честно: listDir — заглушка native до недели 3 MVP
            val raw = manager.listDir(imagePath, "/")
            _left.value = PaneState(path = "/ (импорт хоста)", entries = listOf("(выберите файл через «Импорт»)"))
            _right.value = PaneState(path = "/", entries = listOf(raw))
        }
    }

    fun execute(instanceId: String, op: com.droidramlab.data.files.VirtualDiskFileManager.OpType,
                path: String, target: String?, confirmed: Boolean) {
        viewModelScope.launch {
            val manager = com.droidramlab.data.files.VirtualDiskFileManager(app.filesDir)
            val r = manager.execute(instanceId, op, path, target, confirmed)
            _message.value = when (r) {
                is com.droidramlab.data.files.VirtualDiskFileManager.OpResult.Done ->
                    UiMessage(r.message)
                is com.droidramlab.data.files.VirtualDiskFileManager.OpResult.NeedsSystemConfirm ->
                    UiMessage(r.message, isError = true)
                is com.droidramlab.data.files.VirtualDiskFileManager.OpResult.Failed ->
                    UiMessage(r.reason, isError = true)
            }
        }
    }

    fun clearMessage() { _message.value = null }
}

class ConsoleViewModel(private val app: DroidRamLabApp) : ViewModel() {

    data class ConsoleState(
        val connected: Boolean = false,
        val connectionDetail: String = "adb: не подключено",
        val output: List<String> = emptyList(),
    )

    private val _state = MutableStateFlow(ConsoleState())
    val state: StateFlow<ConsoleState> = _state

    fun connect(instance: Instance) {
        viewModelScope.launch {
            // adb connect 127.0.0.1:<hostfwd> — порт считает QemuRuntime
            val port = 5555 + (instance.id.hashCode().mod(1000)).let { if (it < 0) it + 1000 else it }
            _state.value = ConsoleState(
                connected = false,
                connectionDetail = "adb connect 127.0.0.1:$port — требуется подключённый гость (неделя 2 MVP)",
                output = _state.value.output + listOf(
                    "\$ adb connect 127.0.0.1:$port",
                    "честный статус: гость не запущен или qemu-бэкенд ещё заглушка",
                ),
            )
        }
    }

    fun runCommand(cmd: String) {
        if (cmd.isBlank()) return
        _state.value = _state.value.copy(
            output = _state.value.output + listOf(
                "\$ $cmd",
                "→ команда выполняется через adb shell к экземпляру пользователя; " +
                    "в этой сборке канал подключается на неделе 2 MVP",
            ),
        )
    }
}

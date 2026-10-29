package com.example.beacon.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.beacon.AppContainer
import com.example.beacon.data.BeaconRepository
import com.example.beacon.data.NewItemInput
import com.example.beacon.data.SettingsRepository
import com.example.beacon.domain.model.CaptureMetadata
import com.example.beacon.domain.model.Category
import com.example.beacon.domain.model.Item
import com.example.beacon.domain.watermark.WatermarkContent
import com.example.beacon.location.AddressProvider
import com.example.beacon.photo.PhotoFileStore
import com.example.beacon.photo.WatermarkRenderer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

data class CaptureTarget(
    val itemId: String?,
    val name: String,
    val category: Category,
    val initialPlaceNote: String?,
    val newItem: NewItemInput?,
    val returnToDetail: Boolean,
)

sealed interface PendingCaptureState {
    data object Idle : PendingCaptureState
    data class Processing(val message: String = "正在生成水印") : PendingCaptureState
    data class Ready(val renderedFile: File) : PendingCaptureState
    data class Failed(val message: String) : PendingCaptureState
}

data class PendingCapture(
    val target: CaptureTarget,
    val rawFile: File,
    val metadata: CaptureMetadata,
    val placeNote: String,
    val state: PendingCaptureState,
    val isSaving: Boolean = false,
    val saveError: String? = null,
)

data class SaveCompletedEvent(
    val itemId: String,
    val returnToDetail: Boolean,
    val canUndo: Boolean,
    val undoExpiresAtEpochMillis: Long?,
)

data class UiMessage(val text: String)

class BeaconViewModel(
    private val repository: BeaconRepository,
    private val settingsRepository: SettingsRepository,
    private val photoFileStore: PhotoFileStore,
    private val watermarkRenderer: WatermarkRenderer,
    private val addressProvider: AddressProvider,
) : ViewModel() {
    val items: StateFlow<List<Item>> = repository.items.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        emptyList(),
    )
    val showCoordinates: StateFlow<Boolean> = settingsRepository.showCoordinates.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        true,
    )
    val startupState = repository.startupState

    private val _captureTarget = MutableStateFlow<CaptureTarget?>(null)
    val captureTarget: StateFlow<CaptureTarget?> = _captureTarget.asStateFlow()

    private val _pendingCapture = MutableStateFlow<PendingCapture?>(null)
    val pendingCapture: StateFlow<PendingCapture?> = _pendingCapture.asStateFlow()

    private val _saveCompleted = Channel<SaveCompletedEvent>(Channel.BUFFERED)
    val saveCompleted: Flow<SaveCompletedEvent> = _saveCompleted.receiveAsFlow()

    private val _messages = MutableSharedFlow<UiMessage>(extraBufferCapacity = 4)
    val messages: Flow<UiMessage> = _messages.asSharedFlow()

    private var renderJob: Job? = null
    private var renderGeneration = 0L

    fun observeItem(itemId: String): Flow<Item?> = repository.observeItem(itemId)

    suspend fun getItem(itemId: String): Item? = repository.getItem(itemId)

    fun startNewItem(name: String, category: Category): String? {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return "请填写物品名称"
        if (trimmedName.length > 40) return "物品名称不能超过 40 个字符"
        _captureTarget.value = CaptureTarget(
            itemId = null,
            name = trimmedName,
            category = category,
            initialPlaceNote = null,
            newItem = NewItemInput(trimmedName, category),
            returnToDetail = false,
        )
        return null
    }

    suspend fun startUpdate(itemId: String, returnToDetail: Boolean): Boolean {
        val item = repository.getItem(itemId) ?: return false
        _captureTarget.value = CaptureTarget(
            itemId = item.id,
            name = item.name,
            category = item.category,
            initialPlaceNote = item.placeNote,
            newItem = null,
            returnToDetail = returnToDetail,
        )
        return true
    }

    fun processRawCapture(rawFile: File, metadata: CaptureMetadata) {
        val target = _captureTarget.value ?: run {
            rawFile.delete()
            return
        }
        renderJob?.cancel()
        val initialNote = target.initialPlaceNote.orEmpty()
        val initialPending = PendingCapture(
            target = target,
            rawFile = rawFile,
            metadata = metadata,
            placeNote = initialNote,
            state = PendingCaptureState.Processing("正在读取地点"),
        )
        _pendingCapture.value = initialPending

        renderJob = viewModelScope.launch {
            val address = metadata.location?.let { location ->
                withTimeoutOrNull(ADDRESS_TIMEOUT_MILLIS) {
                    addressProvider.resolve(location.latitude, location.longitude)
                }
            }
            if (_pendingCapture.value?.rawFile != rawFile) return@launch
            val enriched = initialPending.copy(
                metadata = metadata.copy(address = address),
                state = PendingCaptureState.Processing(),
            )
            _pendingCapture.value = enriched
            renderPending(enriched, enriched.placeNote)
        }
    }

    fun updatePendingPlaceNote(note: String) {
        val pending = _pendingCapture.value ?: return
        if (pending.isSaving || note.length > 120) return
        _pendingCapture.value = pending.copy(
            placeNote = note,
            state = PendingCaptureState.Processing("正在更新水印"),
            saveError = null,
        )
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            delay(RENDER_DEBOUNCE_MILLIS)
            val latest = _pendingCapture.value ?: return@launch
            if (latest.rawFile == pending.rawFile) {
                renderPending(latest, note)
            }
        }
    }

    fun retryRender() {
        val pending = _pendingCapture.value ?: return
        if (pending.isSaving || pending.state is PendingCaptureState.Processing) return
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            renderPending(pending, pending.placeNote)
        }
    }

    fun retake() {
        renderJob?.cancel()
        val pending = _pendingCapture.value
        _pendingCapture.value = null
        viewModelScope.launch {
            photoFileStore.deletePending(pending?.rawFile)
            (pending?.state as? PendingCaptureState.Ready)?.renderedFile?.let {
                photoFileStore.deletePending(it)
            }
        }
    }

    fun savePendingCapture() {
        val pending = _pendingCapture.value ?: return
        val rendered = (pending.state as? PendingCaptureState.Ready)?.renderedFile ?: return
        if (pending.isSaving) return
        _pendingCapture.value = pending.copy(isSaving = true)
        viewModelScope.launch {
            val result = repository.saveCapture(
                existingItemId = pending.target.itemId,
                newItem = pending.target.newItem,
                pendingFile = rendered,
                metadata = pending.metadata,
                placeNote = pending.placeNote,
            )
            result.onSuccess { saved ->
                photoFileStore.deletePending(pending.rawFile)
                photoFileStore.deletePending(rendered)
                val complete = SaveCompletedEvent(
                    itemId = saved.itemId,
                    returnToDetail = pending.target.returnToDetail,
                    canUndo = saved.canUndo,
                    undoExpiresAtEpochMillis = saved.undoExpiresAtEpochMillis,
                )
                _pendingCapture.value = null
                _captureTarget.value = null
                _saveCompleted.send(complete)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                _pendingCapture.value = _pendingCapture.value?.copy(
                    isSaving = false,
                    saveError = error.message ?: "保存失败，请重试",
                )
            }
        }
    }

    fun discardCaptureAndClose() {
        renderJob?.cancel()
        val pending = _pendingCapture.value
        _pendingCapture.value = null
        _captureTarget.value = null
        viewModelScope.launch {
            photoFileStore.deletePending(pending?.rawFile)
            (pending?.state as? PendingCaptureState.Ready)?.renderedFile?.let {
                photoFileStore.deletePending(it)
            }
        }
    }

    fun clearCaptureTarget() {
        _captureTarget.value = null
    }

    suspend fun renameItem(itemId: String, name: String): Boolean {
        val success = repository.renameItem(itemId, name)
        if (!success) _messages.emit(UiMessage("未能保存名称"))
        return success
    }

    suspend fun deleteItem(itemId: String): Boolean {
        val success = repository.deleteItem(itemId)
        if (!success) _messages.emit(UiMessage("未能删除物品"))
        return success
    }

    suspend fun createShareCopy(itemId: String): Uri? {
        val uri = repository.createShareCopy(itemId)
        if (uri == null) _messages.emit(UiMessage("无法生成分享照片"))
        return uri
    }

    fun undoLastUpdate() {
        viewModelScope.launch {
            val restored = repository.undoLastUpdate()
            _messages.emit(
                UiMessage(if (restored) "已恢复上一张照片" else "撤销窗口已结束"),
            )
        }
    }

    fun retryStartupCleanup() {
        viewModelScope.launch {
            runCatching { repository.cleanupStartup() }
                .onFailure {
                    if (it is CancellationException) throw it
                    _messages.emit(UiMessage("本地照片清理仍然失败，请稍后重试"))
                }
        }
    }

    fun showMessage(text: String) {
        viewModelScope.launch { _messages.emit(UiMessage(text)) }
    }

    fun setShowCoordinates(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setShowCoordinates(enabled) }
    }

    private suspend fun renderPending(pending: PendingCapture, placeNote: String) {
        val generation = ++renderGeneration
        val current = _pendingCapture.value
        if (current?.rawFile != pending.rawFile) return
        _pendingCapture.value = current.copy(
            metadata = pending.metadata,
            placeNote = placeNote,
            state = PendingCaptureState.Processing(),
        )
        val output = photoFileStore.createRenderedPendingFile()
        try {
            watermarkRenderer.render(
                rawFile = pending.rawFile,
                outputFile = output,
                content = WatermarkContent.create(
                    itemName = pending.target.name,
                    metadata = pending.metadata,
                    placeNote = placeNote,
                    showCoordinates = showCoordinates.value,
                ),
                showCoordinates = showCoordinates.value,
            )
            if (generation != renderGeneration) {
                output.delete()
                return
            }
            val latest = _pendingCapture.value
            if (latest?.rawFile != pending.rawFile) {
                output.delete()
                return
            }
            (latest.state as? PendingCaptureState.Ready)?.renderedFile
                ?.takeIf { it != output }
                ?.delete()
            _pendingCapture.update {
                it?.copy(state = PendingCaptureState.Ready(output))
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            output.delete()
            _pendingCapture.update {
                it?.copy(
                    state = PendingCaptureState.Failed(error.message ?: "水印生成失败"),
                )
            }
        }
    }

    companion object {
        private const val ADDRESS_TIMEOUT_MILLIS = 4_000L
        private const val RENDER_DEBOUNCE_MILLIS = 300L
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(BeaconViewModel::class.java))
            return BeaconViewModel(
                repository = container.beaconRepository,
                settingsRepository = container.settingsRepository,
                photoFileStore = container.photoFileStore,
                watermarkRenderer = container.watermarkRenderer,
                addressProvider = container.addressProvider,
            ) as T
        }
    }
}

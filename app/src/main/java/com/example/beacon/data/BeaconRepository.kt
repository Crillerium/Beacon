package com.example.beacon.data

import android.net.Uri
import com.example.beacon.data.local.ItemDao
import com.example.beacon.data.local.ItemEntity
import com.example.beacon.domain.model.CaptureMetadata
import com.example.beacon.domain.model.Category
import com.example.beacon.domain.model.Item
import com.example.beacon.photo.PhotoCleanupReport
import com.example.beacon.photo.PhotoStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID

data class NewItemInput(
    val name: String,
    val category: Category,
)

data class SaveResult(
    val itemId: String,
    val hadPreviousPhoto: Boolean,
    val canUndo: Boolean,
    val undoExpiresAtEpochMillis: Long?,
)

sealed interface StartupState {
    data object Cleaning : StartupState
    data class Ready(val report: PhotoCleanupReport) : StartupState
    data class Failed(val message: String) : StartupState
}

private data class UndoToken(
    val itemId: String,
    val previousEntity: ItemEntity,
    val undoFileName: String?,
    val newPhotoFileName: String,
    val expiresAtMillis: Long,
)

class BeaconRepository(
    private val itemDao: ItemDao,
    private val photoFileStore: PhotoStore,
    private val applicationScope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutationMutex = Mutex()

    @Volatile
    private var pendingUndo: UndoToken? = null

    private val _startupState = MutableStateFlow<StartupState>(StartupState.Cleaning)
    val startupState: StateFlow<StartupState> = _startupState.asStateFlow()

    val items: Flow<List<Item>> = itemDao.observeAll().map { entities ->
        entities.map(ItemEntity::toDomain)
    }

    fun observeItem(itemId: String): Flow<Item?> =
        itemDao.observeById(itemId).map { it?.toDomain() }

    suspend fun getItem(itemId: String): Item? = itemDao.getById(itemId)?.toDomain()

    suspend fun cleanupStartup(): PhotoCleanupReport {
        _startupState.value = StartupState.Cleaning
        return try {
            mutationMutex.withLock {
                pendingUndo = null
                val initialItems = itemDao.getAll()
                initialItems
                    .filter {
                        it.photoFileName.isNotBlank() &&
                            !photoFileStore.exists(it.photoFileName)
                    }
                    .forEach { itemDao.markPhotoMissing(it.id) }
                val validNames = itemDao.getAll()
                    .map { it.photoFileName }
                    .filter { it.isNotBlank() }
                    .toSet()
                photoFileStore.cleanupStartup(validNames)
            }.also {
                _startupState.value = StartupState.Ready(it)
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            _startupState.value = StartupState.Failed(
                error.message ?: "本地照片清理失败",
            )
            throw error
        }
    }

    suspend fun saveCapture(
        existingItemId: String?,
        newItem: NewItemInput?,
        pendingFile: File,
        metadata: CaptureMetadata,
        placeNote: String?,
    ): Result<SaveResult> = runCatching {
        mutationMutex.withLock {
            if (existingItemId == null) {
                requireNotNull(newItem) { "缺少物品信息" }
                saveNewLocked(newItem, pendingFile, metadata, placeNote)
            } else {
                saveUpdateLocked(existingItemId, pendingFile, metadata, placeNote)
            }
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
    }

    suspend fun undoLastUpdate(): Boolean = mutationMutex.withLock {
        val token = pendingUndo ?: return@withLock false
        if (clock() >= token.expiresAtMillis) {
            finalizeUndoLocked(token)
            return@withLock false
        }

        val current = itemDao.getById(token.itemId) ?: return@withLock false
        if (current.photoFileName != token.newPhotoFileName) {
            finalizeUndoLocked(token)
            return@withLock false
        }

        val previousHasPhoto = token.previousEntity.photoFileName.isNotBlank()
        val fileRestored = if (previousHasPhoto) {
            val undoName = token.undoFileName ?: return@withLock false
            photoFileStore.restoreFromUndo(
                undoFileName = undoName,
                targetPhotoFileName = token.previousEntity.photoFileName,
            )
        } else {
            true
        }
        if (!fileRestored) return@withLock false

        val rows = runCatching { itemDao.update(token.previousEntity) }
            .getOrDefault(0)
        if (rows <= 0) {
            if (previousHasPhoto) {
                photoFileStore.deleteCurrent(token.previousEntity.photoFileName)
            }
            return@withLock false
        }

        photoFileStore.deleteCurrent(token.newPhotoFileName)
        photoFileStore.deleteUndo(token.undoFileName)
        pendingUndo = null
        true
    }

    suspend fun renameItem(itemId: String, newName: String): Boolean =
        mutationMutex.withLock {
            val trimmed = newName.trim()
            if (trimmed.isEmpty() || trimmed.length > 40) return@withLock false
            val current = itemDao.getById(itemId) ?: return@withLock false
            itemDao.update(
                current.copy(
                    name = trimmed,
                    updatedAtEpochMillis = clock(),
                ),
            ) > 0
        }

    suspend fun deleteItem(itemId: String): Boolean = mutationMutex.withLock {
        val current = itemDao.getById(itemId) ?: return@withLock false
        if (pendingUndo?.itemId == itemId) {
            finalizeUndoLocked(pendingUndo!!)
        }
        val rows = itemDao.deleteById(itemId)
        if (rows > 0) {
            photoFileStore.deleteCurrent(current.photoFileName)
            true
        } else {
            false
        }
    }

    suspend fun createShareCopy(itemId: String): Uri? {
        val item = getItem(itemId) ?: return null
        if (!item.hasPhoto) return null
        return photoFileStore.createShareCopy(item.photoFileName)
    }

    private suspend fun saveNewLocked(
        newItem: NewItemInput,
        pendingFile: File,
        metadata: CaptureMetadata,
        placeNote: String?,
    ): SaveResult {
        validateNewItem(newItem)
        val photoFileName = photoFileStore.copyToCurrent(pendingFile)
        val now = clock()
        val entity = ItemEntity(
            id = UUID.randomUUID().toString(),
            name = newItem.name.trim(),
            category = newItem.category.name,
            iconKey = newItem.category.iconKey,
            photoFileName = photoFileName,
            capturedAtEpochMillis = metadata.capturedAtEpochMillis,
            latitude = metadata.location?.latitude,
            longitude = metadata.location?.longitude,
            accuracyMeters = metadata.location?.accuracyMeters,
            address = metadata.address,
            placeNote = placeNote?.trim()?.takeIf { it.isNotEmpty() },
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
            usedCoarseLocation = metadata.location?.usedCoarseLocation ?: false,
        )
        try {
            itemDao.insert(entity)
        } catch (error: Throwable) {
            photoFileStore.deleteCurrent(photoFileName)
            throw error
        }
        finalizeCurrentUndoAfterCommit()
        return SaveResult(
            itemId = entity.id,
            hadPreviousPhoto = false,
            canUndo = false,
            undoExpiresAtEpochMillis = null,
        )
    }

    private suspend fun saveUpdateLocked(
        itemId: String,
        pendingFile: File,
        metadata: CaptureMetadata,
        placeNote: String?,
    ): SaveResult {
        val old = itemDao.getById(itemId) ?: error("物品不存在")
        validatePlaceNote(placeNote)
        val newPhotoFileName = photoFileStore.copyToCurrent(pendingFile)
        val updated = old.copy(
            photoFileName = newPhotoFileName,
            capturedAtEpochMillis = metadata.capturedAtEpochMillis,
            latitude = metadata.location?.latitude,
            longitude = metadata.location?.longitude,
            accuracyMeters = metadata.location?.accuracyMeters,
            address = metadata.address,
            placeNote = placeNote?.trim()?.takeIf { it.isNotEmpty() },
            updatedAtEpochMillis = clock(),
            usedCoarseLocation = metadata.location?.usedCoarseLocation ?: false,
        )
        val rows = try {
            itemDao.update(updated)
        } catch (error: Throwable) {
            photoFileStore.deleteCurrent(newPhotoFileName)
            throw error
        }
        if (rows <= 0) {
            photoFileStore.deleteCurrent(newPhotoFileName)
            error("数据库更新失败")
        }

        finalizeCurrentUndoAfterCommit()
        val undoFileName = photoFileStore.moveToUndo(old.photoFileName, itemId)
        if (old.photoFileName.isNotBlank() && undoFileName == null) {
            // The database already points at the new file. If preserving the old
            // file for undo failed, remove it so it cannot look like a second
            // current photo.
            photoFileStore.deleteCurrent(old.photoFileName)
        }
        val canUndo = old.photoFileName.isBlank() || undoFileName != null
        val undoExpiresAt = if (canUndo) clock() + UNDO_WINDOW_MILLIS else null
        if (canUndo) {
            val token = UndoToken(
                itemId = itemId,
                previousEntity = old,
                undoFileName = undoFileName,
                newPhotoFileName = newPhotoFileName,
                expiresAtMillis = requireNotNull(undoExpiresAt),
            )
            pendingUndo = token
            scheduleUndoExpiry(token)
        }
        return SaveResult(
            itemId = itemId,
            hadPreviousPhoto = old.photoFileName.isNotBlank(),
            canUndo = canUndo,
            undoExpiresAtEpochMillis = undoExpiresAt,
        )
    }

    private suspend fun finalizeCurrentUndoAfterCommit() {
        pendingUndo?.let { finalizeUndoLocked(it) }
    }

    private fun scheduleUndoExpiry(token: UndoToken) {
        applicationScope.launch {
            delay((token.expiresAtMillis - clock()).coerceAtLeast(0L))
            mutationMutex.withLock {
                if (pendingUndo === token) {
                    finalizeUndoLocked(token)
                }
            }
        }
    }

    private suspend fun finalizeUndoLocked(token: UndoToken) {
        photoFileStore.deleteUndo(token.undoFileName)
        if (pendingUndo === token) {
            pendingUndo = null
        }
    }

    private fun validateNewItem(newItem: NewItemInput) {
        val name = newItem.name.trim()
        require(name.isNotEmpty()) { "请填写物品名称" }
        require(name.length <= 40) { "物品名称不能超过 40 个字符" }
    }

    private fun validatePlaceNote(placeNote: String?) {
        require((placeNote?.trim()?.length ?: 0) <= 120) {
            "地点备注不能超过 120 个字符"
        }
    }

    companion object {
        const val UNDO_WINDOW_MILLIS = 5_000L
    }
}

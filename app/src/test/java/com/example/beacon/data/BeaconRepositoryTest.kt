package com.example.beacon.data

import android.net.Uri
import com.example.beacon.data.local.ItemDao
import com.example.beacon.data.local.ItemEntity
import com.example.beacon.domain.model.CaptureMetadata
import com.example.beacon.domain.model.Category
import com.example.beacon.photo.PhotoCleanupReport
import com.example.beacon.photo.PhotoStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BeaconRepositoryTest {
    @Test
    fun new_item_saves_the_place_note_confirmed_after_capture() = runTest {
        val dao = FakeItemDao(emptyList())
        val photos = FakePhotoStore(emptySet())
        val repository = repository(dao, photos)

        val saved = repository.saveCapture(
            existingItemId = null,
            newItem = NewItemInput("耳机", Category.HEADPHONES),
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = "书桌右侧抽屉",
        ).getOrThrow()

        assertEquals("书桌右侧抽屉", dao.getById(saved.itemId)?.placeNote)
    }

    @Test
    fun copy_failure_keeps_existing_record_and_photo() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        val repository = repository(dao, photos)
        photos.failCopy = true

        val result = repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = null,
        )

        assertTrue(result.isFailure)
        assertEquals("old.jpg", dao.getById("item")?.photoFileName)
        assertEquals(setOf("old.jpg"), photos.current)
    }

    @Test
    fun database_update_failure_deletes_new_photo_and_keeps_old_record() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        val repository = repository(dao, photos)
        dao.failNextUpdate = true

        val result = repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = null,
        )

        assertTrue(result.isFailure)
        assertEquals("old.jpg", dao.getById("item")?.photoFileName)
        assertEquals(setOf("old.jpg"), photos.current)
        assertTrue(photos.undo.isEmpty())
    }

    @Test
    fun undo_restores_previous_record_and_photo_inside_window() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        var now = 1_000L
        val repository = repository(dao, photos, clock = { now })

        val saved = repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = "新地点",
        ).getOrThrow()

        assertTrue(saved.canUndo)
        assertEquals(6_000L, saved.undoExpiresAtEpochMillis)
        now = 2_000L
        assertTrue(repository.undoLastUpdate())
        assertEquals("old.jpg", dao.getById("item")?.photoFileName)
        assertEquals(setOf("old.jpg"), photos.current)
        assertTrue(photos.undo.isEmpty())
    }

    @Test
    fun undo_after_deadline_fails_and_deletes_undo_copy() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        var now = 1_000L
        val repository = repository(dao, photos, clock = { now })

        repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = null,
        ).getOrThrow()
        now = 6_000L

        assertFalse(repository.undoLastUpdate())
        assertEquals("new.jpg", dao.getById("item")?.photoFileName)
        assertTrue(photos.current.contains("new.jpg"))
        assertTrue(photos.undo.isEmpty())
    }

    @Test
    fun second_update_replaces_previous_undo_token() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        var now = 1_000L
        val repository = repository(dao, photos, clock = { now })

        repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("first.jpg"),
            metadata = metadata(),
            placeNote = null,
        ).getOrThrow()
        now = 2_000L
        repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("second.jpg"),
            metadata = metadata(),
            placeNote = null,
        ).getOrThrow()

        assertEquals(setOf("second.jpg"), photos.current)
        assertEquals(setOf("undo-first.jpg"), photos.undo)
        assertTrue(repository.undoLastUpdate())
        assertEquals("first.jpg", dao.getById("item")?.photoFileName)
        assertEquals(setOf("first.jpg"), photos.current)
    }

    @Test
    fun failed_undo_database_update_keeps_new_current_record() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        val repository = repository(dao, photos)

        repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = null,
        ).getOrThrow()
        dao.failNextUpdate = true

        assertFalse(repository.undoLastUpdate())
        assertEquals("new.jpg", dao.getById("item")?.photoFileName)
        assertEquals(setOf("new.jpg"), photos.current)
        assertEquals(setOf("undo-old.jpg"), photos.undo)
    }

    @Test
    fun startup_marks_missing_photo_and_removes_orphans() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("orphan.jpg"))
        val repository = repository(dao, photos)

        val report = repository.cleanupStartup()

        assertEquals("", dao.getById("item")?.photoFileName)
        assertEquals(1, report.removedOrphans)
        assertTrue(photos.current.isEmpty())
        assertTrue(repository.startupState.value is StartupState.Ready)
    }

    @Test
    fun deleting_item_discards_pending_undo_and_current_photo() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        val repository = repository(dao, photos)

        repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = null,
        ).getOrThrow()

        assertTrue(repository.deleteItem("item"))
        assertNull(dao.getById("item"))
        assertTrue(photos.current.isEmpty())
        assertTrue(photos.undo.isEmpty())
    }

    @Test
    fun scheduler_cleans_undo_after_window_when_application_keeps_running() = runTest {
        val dao = FakeItemDao(listOf(existingItem()))
        val photos = FakePhotoStore(setOf("old.jpg"))
        val repository = repository(dao, photos, clock = { 1_000L })

        repository.saveCapture(
            existingItemId = "item",
            newItem = null,
            pendingFile = File("new.jpg"),
            metadata = metadata(),
            placeNote = null,
        ).getOrThrow()
        assertFalse(photos.undo.isEmpty())

        advanceTimeBy(BeaconRepository.UNDO_WINDOW_MILLIS + 1L)
        runCurrent()

        assertTrue(photos.undo.isEmpty())
        assertFalse(repository.undoLastUpdate())
    }

    private fun TestScope.repository(
        dao: FakeItemDao,
        photos: FakePhotoStore,
        clock: () -> Long = { 1_000L },
    ) = BeaconRepository(
        itemDao = dao,
        photoFileStore = photos,
        applicationScope = backgroundScope,
        clock = clock,
    )

    private fun existingItem() = ItemEntity(
        id = "item",
        name = "自行车",
        category = Category.BICYCLE.name,
        iconKey = Category.BICYCLE.iconKey,
        photoFileName = "old.jpg",
        capturedAtEpochMillis = 100L,
        latitude = 31.1887,
        longitude = 121.4370,
        accuracyMeters = 8f,
        address = "旧地址",
        placeNote = "旧备注",
        createdAtEpochMillis = 100L,
        updatedAtEpochMillis = 100L,
        usedCoarseLocation = false,
    )

    private fun metadata() = CaptureMetadata(
        capturedAtEpochMillis = 500L,
        location = null,
        address = null,
        timeZoneId = "Asia/Shanghai",
    )

    private class FakeItemDao(initial: List<ItemEntity>) : ItemDao {
        private val state = MutableStateFlow(initial.associateBy(ItemEntity::id))
        var failNextUpdate = false

        override fun observeAll(): Flow<List<ItemEntity>> =
            state.map { it.values.sortedByDescending(ItemEntity::updatedAtEpochMillis) }

        override fun observeById(id: String): Flow<ItemEntity?> = state.map { it[id] }

        override suspend fun getById(id: String): ItemEntity? = state.value[id]

        override suspend fun getAll(): List<ItemEntity> = state.value.values.toList()

        override suspend fun insert(item: ItemEntity) {
            check(item.id !in state.value)
            state.value = state.value + (item.id to item)
        }

        override suspend fun update(item: ItemEntity): Int {
            if (failNextUpdate) {
                failNextUpdate = false
                throw IOException("simulated database failure")
            }
            if (item.id !in state.value) return 0
            state.value = state.value + (item.id to item)
            return 1
        }

        override suspend fun markPhotoMissing(id: String) {
            val item = state.value[id] ?: return
            state.value = state.value + (id to item.copy(photoFileName = ""))
        }

        override suspend fun deleteById(id: String): Int {
            if (id !in state.value) return 0
            state.value = state.value - id
            return 1
        }
    }

    private class FakePhotoStore(initialCurrent: Set<String>) : PhotoStore {
        val current = initialCurrent.toMutableSet()
        val undo = mutableSetOf<String>()
        var failCopy = false

        override fun exists(fileName: String): Boolean = fileName in current

        override suspend fun copyToCurrent(pendingFile: File): String {
            if (failCopy) throw IOException("simulated copy failure")
            val name = pendingFile.name
            current += name
            return name
        }

        override suspend fun moveToUndo(photoFileName: String, itemId: String): String? {
            if (!current.remove(photoFileName)) return null
            val undoName = "undo-$photoFileName"
            undo += undoName
            return undoName
        }

        override suspend fun restoreFromUndo(
            undoFileName: String,
            targetPhotoFileName: String,
        ): Boolean {
            if (undoFileName !in undo) return false
            current += targetPhotoFileName
            return true
        }

        override suspend fun deleteCurrent(photoFileName: String) {
            current -= photoFileName
        }

        override suspend fun deleteUndo(undoFileName: String?) {
            if (undoFileName != null) undo -= undoFileName
        }

        override suspend fun cleanupStartup(
            referencedPhotoNames: Set<String>,
        ): PhotoCleanupReport {
            val orphans = current.count { it !in referencedPhotoNames }
            current.removeAll { it !in referencedPhotoNames }
            val removedUndo = undo.size
            undo.clear()
            return PhotoCleanupReport(
                removedUndo = removedUndo,
                removedOrphans = orphans,
            )
        }

        override suspend fun clearExports() = Unit

        override suspend fun createShareCopy(photoFileName: String): Uri? = null
    }
}

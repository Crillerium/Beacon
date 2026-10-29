package com.example.beacon.photo

import android.net.Uri
import java.io.File

interface PhotoStore {
    fun exists(fileName: String): Boolean

    suspend fun copyToCurrent(pendingFile: File): String

    suspend fun moveToUndo(photoFileName: String, itemId: String): String?

    suspend fun restoreFromUndo(
        undoFileName: String,
        targetPhotoFileName: String,
    ): Boolean

    suspend fun deleteCurrent(photoFileName: String)

    suspend fun deleteUndo(undoFileName: String?)

    suspend fun cleanupStartup(referencedPhotoNames: Set<String>): PhotoCleanupReport

    suspend fun clearExports()

    suspend fun createShareCopy(photoFileName: String): Uri?
}

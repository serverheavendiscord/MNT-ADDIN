package com.example.recorder

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

class RecordingsRepository(private val context: Context) {

    fun loadSavedRecordings(): List<SavedRecordingItem> {
        val items = mutableListOf<SavedRecordingItem>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            val projection =
                arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.DURATION,
                    MediaStore.Video.Media.SIZE,
                    MediaStore.Video.Media.DATE_ADDED,
                )
            val selection =
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? AND ${MediaStore.Video.Media.IS_PENDING} = 0"
            val selectionArgs = arrayOf("%GeForce Infinity%")
            val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

            try {
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    selectionArgs,
                    sortOrder,
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val uri = ContentUris.withAppendedId(collection, id)
                        items.add(
                            SavedRecordingItem(
                                id = id,
                                uri = uri,
                                displayName = cursor.getString(nameCol) ?: "Recording.mp4",
                                durationMs = cursor.getLong(durCol),
                                sizeBytes = cursor.getLong(sizeCol),
                                dateAddedSeconds = cursor.getLong(dateCol),
                            )
                        )
                    }
                }
            } catch (_: Throwable) {
                // Gracefully return empty list if provider query is unavailable
            }
        } else {
            val dir =
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "GeForce Infinity",
                )
            dir.listFiles { f -> f.isFile && f.extension.equals("mp4", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEachIndexed { idx, file ->
                    items.add(
                        SavedRecordingItem(
                            id = idx.toLong(),
                            uri = android.net.Uri.fromFile(file),
                            displayName = file.name,
                            durationMs = 0L,
                            sizeBytes = file.length(),
                            dateAddedSeconds = file.lastModified() / 1000L,
                        )
                    )
                }
        }

        return items
    }

    companion object {
        fun openInExternalGallery(context: Context, item: SavedRecordingItem): Boolean {
            return try {
                val intent =
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(item.uri, "video/mp4")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                context.startActivity(intent)
                true
            } catch (_: Throwable) {
                false
            }
        }

        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 1024.0) {
                String.format("%.2f GB", mb / 1024.0)
            } else {
                String.format("%.1f MB", mb)
            }
        }
    }
}

package com.tekindev.telkit.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val author: String,
    val format: String,
    val filePath: String,
    val coverPath: String? = null,
    val coverColorIndex: Int = 0,
    val totalChapters: Int,
    val currentChapterIndex: Int = 0,
    val currentBlockIndex: Int = 0,
    val progressPercent: Int = 0,
    val fileSizeBytes: Long,
    val addedAt: Long,
    val lastOpenedAt: Long? = null,
    val isFavorite: Boolean = false,
    val shelf: String = SHELF_READING,
) {
    companion object {
        const val SHELF_READING = "READING"
        const val SHELF_FINISHED = "FINISHED"
    }
}

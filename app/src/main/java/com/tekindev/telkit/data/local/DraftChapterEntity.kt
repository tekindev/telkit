package com.tekindev.telkit.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ChapterStatus(
    val storageName: String,
    val displayName: String,
) {
    DRAFT("DRAFT", "Taslak"),
    WRITING("WRITING", "Yazılıyor"),
    REVISED("REVISED", "Düzenlendi"),
    DONE("DONE", "Tamamlandı"),
    ;

    companion object {
        fun fromStorageName(value: String?): ChapterStatus =
            entries.firstOrNull { it.storageName.equals(value, ignoreCase = true) } ?: DRAFT
    }
}

@Entity(
    tableName = "draft_chapters",
    indices = [Index(value = ["draftBookId", "orderIndex"])],
)
data class DraftChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val draftBookId: Long,
    val orderIndex: Int,
    val title: String,
    val summary: String = "",
    val content: String = "",
    val status: String = ChapterStatus.DRAFT.storageName,
    val wordCount: Int = 0,
    val updatedAt: Long,
)

package com.tekindev.telkit.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class StoryNoteCategory(
    val storageName: String,
    val displayName: String,
) {
    CHARACTER("CHARACTER", "Karakter"),
    LOCATION("LOCATION", "Mekan"),
    PLOT("PLOT", "Kurgu"),
    RESEARCH("RESEARCH", "Araştırma"),
    ;

    companion object {
        fun fromStorageName(value: String?): StoryNoteCategory =
            entries.firstOrNull { it.storageName.equals(value, ignoreCase = true) } ?: CHARACTER
    }
}

@Entity(
    tableName = "story_notes",
    indices = [Index(value = ["draftBookId", "category"])],
)
data class StoryNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val draftBookId: Long,
    val category: String,
    val title: String,
    val summary: String = "",
    val details: String = "",
    val updatedAt: Long,
)

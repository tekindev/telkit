package com.tekindev.telkit.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "writing_sessions",
    indices = [Index(value = ["draftBookId", "dateIso"], unique = true)],
)
data class WritingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val draftBookId: Long,
    val dateIso: String,
    val wordsWritten: Int,
    val updatedAt: Long,
)

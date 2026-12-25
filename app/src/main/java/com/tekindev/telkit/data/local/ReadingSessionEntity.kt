package com.tekindev.telkit.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reading_sessions",
    indices = [Index(value = ["bookId", "dateIso"], unique = true)],
)
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long,
    val dateIso: String,
    val durationSeconds: Long = 0L,
    val updatedAt: Long,
)

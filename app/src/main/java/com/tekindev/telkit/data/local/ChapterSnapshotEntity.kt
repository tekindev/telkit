package com.tekindev.telkit.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chapter_snapshots",
    indices = [Index(value = ["chapterId", "createdAt"])],
)
data class ChapterSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val chapterId: Long,
    val label: String,
    val content: String,
    val wordCount: Int,
    val createdAt: Long,
)

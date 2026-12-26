package com.tekindev.telkit.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "draft_books")
data class DraftBookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subtitle: String = "",
    val author: String = "",
    val genre: String = "",
    val synopsis: String = "",
    val coverColorIndex: Int = 0,
    val coverPath: String? = null,
    val targetWordCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

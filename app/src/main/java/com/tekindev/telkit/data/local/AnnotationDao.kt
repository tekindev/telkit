package com.tekindev.telkit.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AnnotationDao {
    @Query(
        """
        SELECT * FROM annotations
        WHERE bookId = :bookId
        ORDER BY chapterIndex ASC, blockIndex ASC, createdAt DESC
        """,
    )
    fun observeAnnotations(bookId: Long): Flow<List<AnnotationEntity>>

    @Query(
        """
        SELECT * FROM annotations
        WHERE bookId = :bookId
        ORDER BY chapterIndex ASC, blockIndex ASC
        """,
    )
    suspend fun getAnnotationsOnce(bookId: Long): List<AnnotationEntity>

    @Query("SELECT * FROM annotations ORDER BY bookId ASC, chapterIndex ASC, blockIndex ASC")
    suspend fun getAllAnnotationsOnce(): List<AnnotationEntity>

    @Insert
    suspend fun insertAnnotation(annotation: AnnotationEntity): Long

    @Update
    suspend fun updateAnnotation(annotation: AnnotationEntity)

    @Delete
    suspend fun deleteAnnotation(annotation: AnnotationEntity)
}

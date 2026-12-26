package com.tekindev.telkit.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingSessionDao {
    @Query("SELECT * FROM reading_sessions ORDER BY dateIso DESC")
    fun observeAllSessions(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions ORDER BY bookId ASC, dateIso ASC")
    suspend fun getAllSessionsOnce(): List<ReadingSessionEntity>

    @Query("SELECT * FROM reading_sessions WHERE bookId = :bookId AND dateIso = :dateIso LIMIT 1")
    suspend fun getSession(bookId: Long, dateIso: String): ReadingSessionEntity?

    @Insert
    suspend fun insertSession(session: ReadingSessionEntity): Long

    @Query(
        """
        UPDATE reading_sessions
        SET durationSeconds = durationSeconds + :deltaSeconds,
            updatedAt = :updatedAt
        WHERE bookId = :bookId AND dateIso = :dateIso
        """,
    )
    suspend fun addDuration(
        bookId: Long,
        dateIso: String,
        deltaSeconds: Long,
        updatedAt: Long,
    )
}

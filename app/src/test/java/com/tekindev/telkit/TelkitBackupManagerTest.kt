package com.tekindev.telkit

import com.tekindev.telkit.domain.backup.BackupChapterSnapshot
import com.tekindev.telkit.domain.backup.BackupDraftBook
import com.tekindev.telkit.domain.backup.BackupDraftChapter
import com.tekindev.telkit.domain.backup.BackupReadingAnnotation
import com.tekindev.telkit.domain.backup.BackupReadingBookmark
import com.tekindev.telkit.domain.backup.BackupReadingSession
import com.tekindev.telkit.domain.backup.BackupStoryNote
import com.tekindev.telkit.domain.backup.BackupWritingSession
import com.tekindev.telkit.domain.backup.TelkitBackupManager
import com.tekindev.telkit.domain.backup.TelkitBackupPayload
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class TelkitBackupManagerTest {

    @Test
    fun zipRoundTripPreservesManifestCountsEntitiesAndCoverBytes() {
        val coverBytes = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x11, 0x22, 0x33, 0x44, 0x55,
        )
        val payload = TelkitBackupPayload(
            createdAt = 1_798_269_000_000L,
            draftBooks = listOf(
                BackupDraftBook(
                    oldId = 10L,
                    title = "Gece Yolculuğu",
                    subtitle = "Bir Roman",
                    author = "Tekindev",
                    genre = "Roman",
                    synopsis = "Uzun bir gece hikâyesi.",
                    coverColorIndex = 3,
                    coverEntryName = "${TelkitBackupManager.COVERS_PREFIX}draft_10.png",
                    targetWordCount = 50_000,
                    createdAt = 1_798_200_000_000L,
                    updatedAt = 1_798_260_000_000L,
                ),
            ),
            draftChapters = listOf(
                BackupDraftChapter(
                    oldId = 101L,
                    oldDraftBookId = 10L,
                    orderIndex = 0,
                    title = "Bölüm 1",
                    summary = "Açılış",
                    content = "Gece başladı ve yıldızlar parladı.",
                    status = "WRITING",
                    wordCount = 5,
                    updatedAt = 1_798_260_000_000L,
                ),
            ),
            storyNotes = listOf(
                BackupStoryNote(
                    oldDraftBookId = 10L,
                    category = "CHARACTER",
                    title = "Deniz",
                    summary = "Başkahraman",
                    details = "Eski bir fener bekçisi.",
                    updatedAt = 1_798_260_000_000L,
                ),
            ),
            chapterSnapshots = listOf(
                BackupChapterSnapshot(
                    oldChapterId = 101L,
                    label = "İlk taslak",
                    content = "Gece başladı.",
                    wordCount = 2,
                    createdAt = 1_798_250_000_000L,
                ),
            ),
            writingSessions = listOf(
                BackupWritingSession(
                    oldDraftBookId = 10L,
                    dateIso = "2026-12-26",
                    wordsWritten = 120,
                    updatedAt = 1_798_260_000_000L,
                ),
            ),
            readingAnnotations = listOf(
                BackupReadingAnnotation(
                    bookTitle = "Gerçek Kendiliği Ararken",
                    chapterIndex = 1,
                    blockIndex = 4,
                    startOffset = 0,
                    endOffset = 18,
                    selectedText = "Örnek alıntı metni",
                    noteText = "Önemli düşünce",
                    highlightColor = "AMBER",
                    createdAt = 1_798_261_000_000L,
                ),
            ),
            readingBookmarks = listOf(
                BackupReadingBookmark(
                    bookTitle = "Gerçek Kendiliği Ararken",
                    chapterIndex = 2,
                    blockIndex = 0,
                    label = "Bölüm 3",
                    createdAt = 1_798_261_500_000L,
                ),
            ),
            readingSessions = listOf(
                BackupReadingSession(
                    bookTitle = "Gerçek Kendiliği Ararken",
                    dateIso = "2026-12-26",
                    durationSeconds = 900L,
                    updatedAt = 1_798_262_000_000L,
                ),
            ),
        )

        val baos = ByteArrayOutputStream()
        TelkitBackupManager.writeBackupZip(
            payload = payload,
            coverBytesByName = mapOf("${TelkitBackupManager.COVERS_PREFIX}draft_10.png" to coverBytes),
            outputStream = baos,
        )

        val (restored, restoredCovers) = TelkitBackupManager.readBackupZip(
            ByteArrayInputStream(baos.toByteArray()),
        )
        val summary = TelkitBackupManager.buildSummary(restored)

        assertEquals(1, summary.draftBookCount)
        assertEquals(1, summary.chapterCount)
        assertEquals(1, summary.storyNoteCount)
        assertEquals(1, summary.snapshotCount)
        assertEquals(1, summary.writingSessionCount)
        assertEquals(1, summary.coverCount)
        assertEquals(1, summary.readingAnnotationCount)
        assertEquals(1, summary.readingBookmarkCount)
        assertEquals(1, summary.readingSessionCount)

        assertEquals("Gece Yolculuğu", restored.draftBooks.single().title)
        assertEquals("Gece başladı ve yıldızlar parladı.", restored.draftChapters.single().content)
        assertEquals("Deniz", restored.storyNotes.single().title)
        assertEquals("İlk taslak", restored.chapterSnapshots.single().label)
        assertEquals("Önemli düşünce", restored.readingAnnotations.single().noteText)
        assertEquals("Bölüm 3", restored.readingBookmarks.single().label)

        val restoredCover = restoredCovers["${TelkitBackupManager.COVERS_PREFIX}draft_10.png"]
        assertNotNull(restoredCover)
        assertArrayEquals(coverBytes, restoredCover)
    }

    @Test(expected = IllegalArgumentException::class)
    fun readBackupZipRejectsZipWithoutManifest() {
        val baos = ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("other.txt"))
            zip.write("merhaba".toByteArray())
            zip.closeEntry()
        }
        TelkitBackupManager.readBackupZip(ByteArrayInputStream(baos.toByteArray()))
    }
}

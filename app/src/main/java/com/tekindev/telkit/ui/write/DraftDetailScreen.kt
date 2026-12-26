package com.tekindev.telkit.ui.write

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tekindev.telkit.data.local.ChapterStatus
import com.tekindev.telkit.data.local.DraftBookEntity
import com.tekindev.telkit.data.local.DraftChapterEntity
import com.tekindev.telkit.data.local.StoryNoteCategory
import com.tekindev.telkit.data.local.StoryNoteEntity
import com.tekindev.telkit.ui.components.BookCoverPalettes

private enum class DraftDetailTab(val label: String) {
    CHAPTERS("Bölümler"),
    STORY_NOTES("Evren Defteri"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DraftDetailScreen(
    book: DraftBookEntity?,
    chapters: List<DraftChapterEntity>,
    storyNotes: List<StoryNoteEntity>,
    onBackClick: () -> Unit,
    onOpenChapterClick: (Long) -> Unit,
    onOpenCoverStudioClick: () -> Unit,
    onImportChaptersFromFileClick: () -> Unit,
    onPublishToLibraryClick: (DraftBookEntity, List<DraftChapterEntity>) -> Unit,
    onExportEpubClick: (DraftBookEntity, List<DraftChapterEntity>) -> Unit,
    onExportPdfClick: (DraftBookEntity, List<DraftChapterEntity>) -> Unit,
    onExportMarkdownClick: (DraftBookEntity, List<DraftChapterEntity>) -> Unit,
    onExportHtmlClick: (DraftBookEntity, List<DraftChapterEntity>) -> Unit,
    onExportTxtClick: (DraftBookEntity, List<DraftChapterEntity>) -> Unit,
    onUpdateBook: (
        book: DraftBookEntity,
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        synopsis: String,
        coverColorIndex: Int,
        targetWordCount: Int,
    ) -> Unit,
    onAddChapter: (title: String, summary: String) -> Unit,
    onUpdateChapterMeta: (chapterId: Long, title: String, summary: String, status: ChapterStatus) -> Unit,
    onMoveChapter: (chapterId: Long, moveUp: Boolean) -> Unit,
    onDeleteChapter: (DraftChapterEntity) -> Unit,
    onUpsertStoryNote: (
        existingId: Long?,
        category: StoryNoteCategory,
        title: String,
        summary: String,
        details: String,
    ) -> Unit,
    onDeleteStoryNote: (StoryNoteEntity) -> Unit,
) {
    var activeTab by remember { mutableStateOf(DraftDetailTab.CHAPTERS) }
    var selectedNoteCategory by remember { mutableStateOf<StoryNoteCategory?>(null) }
    var showEditBookDialog by remember { mutableStateOf(false) }
    var showAddChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<DraftChapterEntity?>(null) }
    var statusDialogChapter by remember { mutableStateOf<DraftChapterEntity?>(null) }
    var deletingChapter by remember { mutableStateOf<DraftChapterEntity?>(null) }
    var showCreateNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<StoryNoteEntity?>(null) }
    var deletingNote by remember { mutableStateOf<StoryNoteEntity?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }

    val filteredNotes = remember(storyNotes, selectedNoteCategory) {
        if (selectedNoteCategory == null) {
            storyNotes
        } else {
            storyNotes.filter { StoryNoteCategory.fromStorageName(it.category) == selectedNoteCategory }
        }
    }

    val totalWords = remember(chapters) { chapters.sumOf { it.wordCount } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = book?.title ?: "Taslak Kitap",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Yaz ekranına dön" },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (book != null) {
                        IconButton(
                            onClick = { showExportSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Kitabı yayınla veya dışa aktar" },
                        ) {
                            Icon(Icons.Rounded.Publish, contentDescription = null)
                        }
                        IconButton(
                            onClick = onOpenCoverStudioClick,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Kapak tasarla" },
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null)
                        }
                        IconButton(
                            onClick = { showEditBookDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Kitap künyesini düzenle" },
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        floatingActionButton = {
            if (book != null) {
                if (activeTab == DraftDetailTab.CHAPTERS) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddChapterDialog = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Yeni Bölüm") },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.semantics { contentDescription = "Yeni bölüm ekle" },
                    )
                } else {
                    ExtendedFloatingActionButton(
                        onClick = { showCreateNoteDialog = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Yeni Not") },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.semantics { contentDescription = "Yeni evren notu ekle" },
                    )
                }
            }
        },
    ) { innerPadding ->
        if (book == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Taslak kitap bulunamadı.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 16.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "overview") {
                    DraftOverviewCard(
                        book = book,
                        chapterCount = chapters.size,
                        totalWords = totalWords,
                        onOpenCoverStudioClick = onOpenCoverStudioClick,
                        onOpenExportClick = { showExportSheet = true },
                    )
                }

                item(key = "tabs") {
                    val tabs = DraftDetailTab.entries
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val label = if (tab == DraftDetailTab.STORY_NOTES && storyNotes.isNotEmpty()) {
                                "${tab.label} (${storyNotes.size})"
                            } else {
                                tab.label
                            }
                            SegmentedButton(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                                icon = {},
                                label = { Text(label, maxLines = 1) },
                            )
                        }
                    }
                }

                if (activeTab == DraftDetailTab.CHAPTERS) {
                    item(key = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Bölümler",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.semantics { heading() },
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                TextButton(
                                    onClick = onImportChaptersFromFileClick,
                                    modifier = Modifier.semantics {
                                        contentDescription = "Word, PDF veya TXT dosyasından bölüm ekle"
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.UploadFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Dosyadan Ekle")
                                }
                                Text(
                                    text = "${chapters.size} bölüm",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    itemsIndexed(
                        items = chapters,
                        key = { _, ch -> ch.id },
                    ) { index, chapter ->
                        ChapterItemCard(
                            chapter = chapter,
                            position = index + 1,
                            canMoveUp = index > 0,
                            canMoveDown = index < chapters.lastIndex,
                            onClick = { onOpenChapterClick(chapter.id) },
                            onChangeStatusClick = { statusDialogChapter = chapter },
                            onMoveUpClick = { onMoveChapter(chapter.id, true) },
                            onMoveDownClick = { onMoveChapter(chapter.id, false) },
                            onEditMetaClick = { editingChapter = chapter },
                            onDeleteClick = { deletingChapter = chapter },
                        )
                    }
                } else {
                    item(key = "note_filters") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            FilterChip(
                                selected = selectedNoteCategory == null,
                                onClick = { selectedNoteCategory = null },
                                label = { Text("Tümü") },
                            )
                            StoryNoteCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedNoteCategory == cat,
                                    onClick = { selectedNoteCategory = cat },
                                    label = { Text(cat.displayName) },
                                )
                            }
                        }
                    }

                    if (filteredNotes.isEmpty()) {
                        item(key = "notes_empty") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    text = "Bu kitap için henüz karakter, mekan veya kurgu notu eklenmemiş. \"Yeni Not\" düğmesiyle evrenini kaydetmeye başla.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp),
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = filteredNotes,
                            key = { _, n -> "note_${n.id}" },
                        ) { _, note ->
                            StoryNoteCard(
                                note = note,
                                onClick = { editingNote = note },
                                onDeleteClick = { deletingNote = note },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditBookDialog && book != null) {
        DraftBookEditorDialog(
            dialogTitle = "Kitap Künyesini Düzenle",
            confirmLabel = "Kaydet",
            initialBook = book,
            onDismiss = { showEditBookDialog = false },
            onSave = { title, subtitle, author, genre, synopsis, colorIdx, targetWords ->
                showEditBookDialog = false
                onUpdateBook(book, title, subtitle, author, genre, synopsis, colorIdx, targetWords)
            },
        )
    }

    if (showAddChapterDialog) {
        ChapterMetaDialog(
            dialogTitle = "Yeni Bölüm",
            confirmLabel = "Ekle",
            initialTitle = "Bölüm ${chapters.size + 1}",
            initialSummary = "",
            onDismiss = { showAddChapterDialog = false },
            onSave = { title, summary ->
                showAddChapterDialog = false
                onAddChapter(title, summary)
            },
        )
    }

    editingChapter?.let { ch ->
        ChapterMetaDialog(
            dialogTitle = "Bölüm Bilgisi",
            confirmLabel = "Kaydet",
            initialTitle = ch.title,
            initialSummary = ch.summary,
            onDismiss = { editingChapter = null },
            onSave = { title, summary ->
                editingChapter = null
                onUpdateChapterMeta(
                    ch.id,
                    title,
                    summary,
                    ChapterStatus.fromStorageName(ch.status),
                )
            },
        )
    }

    statusDialogChapter?.let { ch ->
        val currentStatus = ChapterStatus.fromStorageName(ch.status)
        AlertDialog(
            onDismissRequest = { statusDialogChapter = null },
            title = { Text("Bölüm Durumu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ChapterStatus.entries.forEach { status ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) {
                                    statusDialogChapter = null
                                    onUpdateChapterMeta(ch.id, ch.title, ch.summary, status)
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = status == currentStatus,
                                onClick = null,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = status.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { statusDialogChapter = null }) {
                    Text("Kapat")
                }
            },
        )
    }

    deletingChapter?.let { ch ->
        AlertDialog(
            onDismissRequest = { deletingChapter = null },
            title = { Text("Bölümü Sil") },
            text = { Text("\"${ch.title}\" bölümü kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingChapter = null
                        onDeleteChapter(ch)
                    },
                ) {
                    Text("Sil", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingChapter = null }) {
                    Text("İptal")
                }
            },
        )
    }

    if (showCreateNoteDialog) {
        StoryNoteEditorDialog(
            dialogTitle = "Yeni Evren Notu",
            confirmLabel = "Ekle",
            initialNote = null,
            defaultCategory = selectedNoteCategory ?: StoryNoteCategory.CHARACTER,
            onDismiss = { showCreateNoteDialog = false },
            onSave = { cat, title, summary, details ->
                showCreateNoteDialog = false
                onUpsertStoryNote(null, cat, title, summary, details)
            },
        )
    }

    editingNote?.let { note ->
        StoryNoteEditorDialog(
            dialogTitle = "Evren Notunu Düzenle",
            confirmLabel = "Kaydet",
            initialNote = note,
            defaultCategory = StoryNoteCategory.fromStorageName(note.category),
            onDismiss = { editingNote = null },
            onSave = { cat, title, summary, details ->
                editingNote = null
                onUpsertStoryNote(note.id, cat, title, summary, details)
            },
        )
    }

    deletingNote?.let { note ->
        AlertDialog(
            onDismissRequest = { deletingNote = null },
            title = { Text("Notu Sil") },
            text = { Text("\"${note.title}\" notu kalıcı olarak silinecek.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingNote = null
                        onDeleteStoryNote(note)
                    },
                ) {
                    Text("Sil", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingNote = null }) {
                    Text("İptal")
                }
            },
        )
    }

    if (showExportSheet && book != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Kitabı Yayınla ve Dışa Aktar",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "\"${book.title}\" • ${chapters.size} bölüm • $totalWords kelime",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                ExportSheetOptionRow(
                    icon = Icons.Rounded.LocalLibrary,
                    title = "Telkit Kütüphanesine Ekle",
                    subtitle = "EPUB 3 olarak kütüphaneye ekle ve hemen oku",
                    emphasized = true,
                    onClick = {
                        showExportSheet = false
                        onPublishToLibraryClick(book, chapters)
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ExportSheetOptionRow(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    title = "EPUB 3 (.epub) olarak dışa aktar",
                    subtitle = "E-kitap okuyucular için kapaklı ve içindekiler destekli",
                    onClick = {
                        showExportSheet = false
                        onExportEpubClick(book, chapters)
                    },
                )
                ExportSheetOptionRow(
                    icon = Icons.Rounded.PictureAsPdf,
                    title = "PDF (.pdf) olarak dışa aktar",
                    subtitle = "Kapak ve sayfa numaralı baskıya hazır düzen",
                    onClick = {
                        showExportSheet = false
                        onExportPdfClick(book, chapters)
                    },
                )
                ExportSheetOptionRow(
                    icon = Icons.Rounded.Description,
                    title = "Markdown (.md) olarak dışa aktar",
                    subtitle = "Biçimlendirmesi korunmuş düzenlenebilir metin",
                    onClick = {
                        showExportSheet = false
                        onExportMarkdownClick(book, chapters)
                    },
                )
                ExportSheetOptionRow(
                    icon = Icons.Rounded.Html,
                    title = "HTML (.html) olarak dışa aktar",
                    subtitle = "Tarayıcıda okunabilen şık tek sayfa kitap",
                    onClick = {
                        showExportSheet = false
                        onExportHtmlClick(book, chapters)
                    },
                )
                ExportSheetOptionRow(
                    icon = Icons.AutoMirrored.Rounded.TextSnippet,
                    title = "Düz Metin (.txt) olarak dışa aktar",
                    subtitle = "Evrensel sade metin dosyası",
                    onClick = {
                        showExportSheet = false
                        onExportTxtClick(book, chapters)
                    },
                )
            }
        }
    }
}

@Composable
private fun ExportSheetOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    emphasized: Boolean = false,
) {
    val bgColor = if (emphasized) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val iconTint = if (emphasized) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val titleColor = if (emphasized) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (emphasized) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                )
            }
        }
    }
}

@Composable
internal fun StoryNoteCard(
    note: StoryNoteEntity,
    onClick: () -> Unit,
    onDeleteClick: (() -> Unit)? = null,
) {
    val category = StoryNoteCategory.fromStorageName(note.category)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 9.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = category.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (note.summary.isNotBlank()) {
                    Text(
                        text = note.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (note.details.isNotBlank()) {
                    Text(
                        text = note.details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onDeleteClick != null) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = "${note.title} notunu sil" },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoryNoteEditorDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialNote: StoryNoteEntity?,
    defaultCategory: StoryNoteCategory = StoryNoteCategory.CHARACTER,
    onDismiss: () -> Unit,
    onSave: (category: StoryNoteCategory, title: String, summary: String, details: String) -> Unit,
) {
    var category by remember(initialNote) {
        mutableStateOf(
            initialNote?.let { StoryNoteCategory.fromStorageName(it.category) } ?: defaultCategory,
        )
    }
    var title by remember(initialNote) { mutableStateOf(initialNote?.title.orEmpty()) }
    var summary by remember(initialNote) { mutableStateOf(initialNote?.summary.orEmpty()) }
    var details by remember(initialNote) { mutableStateOf(initialNote?.details.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StoryNoteCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Başlık / İsim") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Rol / Kısa Özet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Ayrıntılı Notlar") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(category, title, summary, details) },
                enabled = title.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )
}

@Composable
private fun DraftOverviewCard(
    book: DraftBookEntity,
    chapterCount: Int,
    totalWords: Int,
    onOpenCoverStudioClick: () -> Unit,
    onOpenExportClick: () -> Unit,
) {
    val progressFraction = if (book.targetWordCount > 0) {
        (totalWords.toFloat() / book.targetWordCount.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DraftCoverThumbnail(
                    book = book,
                    modifier = Modifier
                        .width(70.dp)
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onOpenCoverStudioClick),
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (book.subtitle.isNotBlank()) {
                        Text(
                            text = book.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = buildString {
                            append(book.author.ifBlank { "Yazar" })
                            if (book.genre.isNotBlank()) append(" • ${book.genre}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "$chapterCount bölüm • $totalWords kelime",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (book.synopsis.isNotBlank()) {
                Text(
                    text = book.synopsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (progressFraction != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Hedef: $totalWords / ${book.targetWordCount} kelime",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "%${(progressFraction * 100).toInt()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenCoverStudioClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kapak Tasarla")
            }

            FilledTonalButton(
                onClick = onOpenExportClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Yayınla / Dışa Aktar")
            }
        }
    }
}

@Composable
private fun ChapterItemCard(
    chapter: DraftChapterEntity,
    position: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onChangeStatusClick: () -> Unit,
    onMoveUpClick: () -> Unit,
    onMoveDownClick: () -> Unit,
    onEditMetaClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val status = ChapterStatus.fromStorageName(chapter.status)
    val badgeBg = when (status) {
        ChapterStatus.DRAFT -> MaterialTheme.colorScheme.surfaceContainerHighest
        ChapterStatus.WRITING -> MaterialTheme.colorScheme.primaryContainer
        ChapterStatus.REVISED -> MaterialTheme.colorScheme.secondaryContainer
        ChapterStatus.DONE -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeFg = when (status) {
        ChapterStatus.DRAFT -> MaterialTheme.colorScheme.onSurfaceVariant
        ChapterStatus.WRITING -> MaterialTheme.colorScheme.onPrimaryContainer
        ChapterStatus.REVISED -> MaterialTheme.colorScheme.onSecondaryContainer
        ChapterStatus.DONE -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "$position. bölüm: ${chapter.title}. Durum ${status.displayName}. ${chapter.wordCount} kelime. Düzenlemek için dokun."
            },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$position",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (chapter.summary.isNotBlank()) {
                    Text(
                        text = chapter.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(badgeBg)
                            .padding(horizontal = 9.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = status.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(
                        text = "${chapter.wordCount} kelime",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "${chapter.title} bölüm seçenekleri" },
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Durumu Değiştir") },
                        leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onChangeStatusClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Yukarı Taşı") },
                        leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
                        enabled = canMoveUp,
                        onClick = {
                            showMenu = false
                            onMoveUpClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Aşağı Taşı") },
                        leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                        enabled = canMoveDown,
                        onClick = {
                            showMenu = false
                            onMoveDownClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Bölüm Bilgisi") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onEditMetaClick()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Sil", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDeleteClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterMetaDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialTitle: String,
    initialSummary: String,
    onDismiss: () -> Unit,
    onSave: (title: String, summary: String) -> Unit,
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var summary by remember(initialSummary) { mutableStateOf(initialSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Bölüm Başlığı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Kısa Özet (isteğe bağlı)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, summary) },
                enabled = title.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )
}

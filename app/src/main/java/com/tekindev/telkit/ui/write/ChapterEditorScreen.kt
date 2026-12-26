package com.tekindev.telkit.ui.write

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tekindev.telkit.data.local.ChapterSnapshotEntity
import com.tekindev.telkit.data.local.StoryNoteCategory
import com.tekindev.telkit.data.local.StoryNoteEntity
import com.tekindev.telkit.data.preferences.ReaderFontFamily
import com.tekindev.telkit.data.preferences.ReaderSettings
import com.tekindev.telkit.data.preferences.TtsSettings
import com.tekindev.telkit.data.repository.DraftRepository
import com.tekindev.telkit.data.tts.TelkitTtsController
import com.tekindev.telkit.data.tts.splitTextForTts
import com.tekindev.telkit.domain.writing.DraftDocumentImporter
import com.tekindev.telkit.domain.writing.MarkdownTextFormatter
import com.tekindev.telkit.domain.writing.TextEditResult
import com.tekindev.telkit.domain.writing.WritingHistoryStack
import com.tekindev.telkit.domain.writing.WritingMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChapterEditorScreen(
    draftId: Long,
    chapterId: Long,
    repository: DraftRepository,
    readerSettings: ReaderSettings,
    ttsSettings: TtsSettings,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val storyNotes by remember(draftId) { repository.observeStoryNotes(draftId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val snapshots by remember(chapterId) { repository.observeSnapshots(chapterId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var isLoading by remember(chapterId) { mutableStateOf(true) }
    var loadError by remember(chapterId) { mutableStateOf<String?>(null) }

    var titleText by remember(chapterId) { mutableStateOf("") }
    var fieldValue by remember(chapterId) { mutableStateOf(TextFieldValue("")) }
    var historyStack by remember(chapterId) { mutableStateOf(WritingHistoryStack("")) }
    var canUndo by remember(chapterId) { mutableStateOf(false) }
    var canRedo by remember(chapterId) { mutableStateOf(false) }
    var lastSavedTitle by remember(chapterId) { mutableStateOf("") }
    var lastSavedContent by remember(chapterId) { mutableStateOf("") }
    var saveStatusLabel by remember(chapterId) { mutableStateOf("Kaydedildi") }
    var isFocusMode by remember(chapterId) { mutableStateOf(false) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showCreateNoteDialog by remember { mutableStateOf(false) }
    var showSnapshotDialog by remember { mutableStateOf(false) }
    var showSnapshotsSheet by remember { mutableStateOf(false) }
    var showPreviewSheet by remember { mutableStateOf(false) }
    var noteFilterCategory by remember { mutableStateOf<StoryNoteCategory?>(null) }

    val appendDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    DraftDocumentImporter.importFromUri(context, uri)
                }.onSuccess { imported ->
                    val currentText = fieldValue.text
                    if (currentText.isNotBlank()) {
                        repository.createSnapshot(
                            chapterId = chapterId,
                            label = "Dosya aktarma öncesi otomatik yedek",
                            content = currentText,
                        )
                    }
                    val importedText = if (imported.chapters.size > 1) {
                        imported.chapters
                            .filter { it.content.isNotBlank() }
                            .joinToString("\n\n") { ch -> "## ${ch.title}\n\n${ch.content}" }
                    } else {
                        imported.chapters.firstOrNull()?.content.orEmpty()
                    }.trim()

                    if (importedText.isBlank()) {
                        Toast.makeText(context, "Dosyadan okunabilir metin çıkarılamadı.", Toast.LENGTH_SHORT).show()
                        return@onSuccess
                    }

                    val updated = if (currentText.isBlank()) {
                        importedText
                    } else {
                        "${currentText.trimEnd()}\n\n$importedText"
                    }
                    historyStack.push(updated)
                    canUndo = historyStack.canUndo
                    canRedo = historyStack.canRedo
                    fieldValue = TextFieldValue(
                        text = updated,
                        selection = TextRange(updated.length),
                    )
                    Toast.makeText(context, "Belge metni bölüme eklendi.", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        err.localizedMessage ?: "Belge aktarılamadı.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    // TTS playback state inside the editor
    var isTtsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var speakChunks by remember { mutableStateOf<List<String>>(emptyList()) }
    var speakChunkIdx by remember { mutableIntStateOf(0) }

    val latestSpeaking by rememberUpdatedState(isSpeaking)
    val latestChunks by rememberUpdatedState(speakChunks)
    val latestChunkIdx by rememberUpdatedState(speakChunkIdx)
    val latestTtsSettings by rememberUpdatedState(ttsSettings)

    val ttsController = remember(context) {
        var controllerRef: TelkitTtsController? = null
        controllerRef = TelkitTtsController(
            context = context,
            onReadyChanged = { ready -> isTtsReady = ready },
            onBlockFinished = { utt ->
                if (!latestSpeaking || !utt.startsWith("draft_tts_")) return@TelkitTtsController
                val next = latestChunkIdx + 1
                val chunks = latestChunks
                if (next < chunks.size) {
                    speakChunkIdx = next
                    controllerRef?.speak(
                        text = chunks[next],
                        settings = latestTtsSettings,
                        utteranceId = "draft_tts_$next",
                    )
                } else {
                    isSpeaking = false
                }
            },
            onError = { err ->
                isSpeaking = false
                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            },
        )
        controllerRef
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.shutdown() }
    }

    fun toggleTts() {
        if (isSpeaking) {
            ttsController.stop()
            isSpeaking = false
            return
        }
        val cleanText = fieldValue.text
            .replace("* * *", " ")
            .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
            .replace(Regex("^>\\s*", RegexOption.MULTILINE), "")
            .replace("**", "")
            .replace("*", "")
            .trim()
        if (cleanText.isBlank()) {
            Toast.makeText(context, "Dinlemek için önce biraz metin yaz.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isTtsReady) {
            Toast.makeText(context, "Ses motoru hazırlanıyor, tekrar dene.", Toast.LENGTH_SHORT).show()
            return
        }
        val chunks = splitTextForTts(cleanText)
        if (chunks.isEmpty()) return
        speakChunks = chunks
        speakChunkIdx = 0
        isSpeaking = true
        val ok = ttsController.speak(
            text = chunks[0],
            settings = ttsSettings,
            utteranceId = "draft_tts_0",
        )
        if (!ok) {
            isSpeaking = false
            Toast.makeText(context, "Sesli okuma başlatılamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    val latestTitle by rememberUpdatedState(titleText)
    val latestContent by rememberUpdatedState(fieldValue.text)
    val latestSavedTitle by rememberUpdatedState(lastSavedTitle)
    val latestSavedContent by rememberUpdatedState(lastSavedContent)

    LaunchedEffect(chapterId) {
        isLoading = true
        loadError = null
        val chapter = repository.getChapterById(chapterId)
        if (chapter == null) {
            loadError = "Bölüm bulunamadı."
        } else {
            titleText = chapter.title
            fieldValue = TextFieldValue(
                text = chapter.content,
                selection = TextRange(chapter.content.length),
            )
            historyStack = WritingHistoryStack(chapter.content)
            canUndo = false
            canRedo = false
            lastSavedTitle = chapter.title
            lastSavedContent = chapter.content
            saveStatusLabel = "Kaydedildi"
        }
        isLoading = false
    }

    // Debounced auto-save (800 ms after last keystroke)
    LaunchedEffect(isLoading, titleText, fieldValue.text) {
        if (isLoading || loadError != null) return@LaunchedEffect
        if (titleText == lastSavedTitle && fieldValue.text == lastSavedContent) {
            saveStatusLabel = "Kaydedildi"
            return@LaunchedEffect
        }
        saveStatusLabel = "Kaydediliyor…"
        delay(800L)
        repository.updateChapterContent(chapterId, titleText, fieldValue.text)
        lastSavedTitle = titleText
        lastSavedContent = fieldValue.text
        saveStatusLabel = "Kaydedildi"
    }

    // Flush unsaved changes immediately when leaving editor (non-cancelled IO scope)
    DisposableEffect(chapterId) {
        onDispose {
            if (!isLoading && loadError == null &&
                (latestTitle != latestSavedTitle || latestContent != latestSavedContent)
            ) {
                val titleToSave = latestTitle
                val contentToSave = latestContent
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    repository.updateChapterContent(chapterId, titleToSave, contentToSave)
                }
            }
        }
    }

    fun applyFormat(transform: (String, Int, Int) -> TextEditResult) {
        val result = transform(
            fieldValue.text,
            fieldValue.selection.start,
            fieldValue.selection.end,
        )
        historyStack.push(result.text)
        canUndo = historyStack.canUndo
        canRedo = historyStack.canRedo
        fieldValue = TextFieldValue(
            text = result.text,
            selection = TextRange(result.selectionStart, result.selectionEnd),
        )
    }

    fun performUndo() {
        val previous = historyStack.undo() ?: return
        canUndo = historyStack.canUndo
        canRedo = historyStack.canRedo
        fieldValue = TextFieldValue(
            text = previous,
            selection = TextRange(previous.length),
        )
    }

    fun performRedo() {
        val next = historyStack.redo() ?: return
        canUndo = historyStack.canUndo
        canRedo = historyStack.canRedo
        fieldValue = TextFieldValue(
            text = next,
            selection = TextRange(next.length),
        )
    }

    val resolvedFontFamily = when (readerSettings.fontFamily) {
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.SANS -> FontFamily.SansSerif
        ReaderFontFamily.MONO -> FontFamily.Monospace
        ReaderFontFamily.CURSIVE -> FontFamily.Cursive
    }
    val bodyStyle = TextStyle(
        fontFamily = resolvedFontFamily,
        fontSize = readerSettings.fontSizeSp.coerceIn(15f, 24f).sp,
        lineHeight = (readerSettings.fontSizeSp.coerceIn(15f, 24f) * readerSettings.lineHeightMultiplier.coerceIn(1.3f, 2.0f)).sp,
        color = MaterialTheme.colorScheme.onBackground,
    )
    val metrics = remember(fieldValue.text) { WritingMetrics.analyze(fieldValue.text) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding(),
        ) {
            AnimatedVisibility(
                visible = !isFocusMode,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
            ) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = titleText.ifBlank { "Bölüm" },
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = saveStatusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Bölümlere dön" },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { toggleTts() },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = if (isSpeaking) {
                                        "Sesli okumayı durdur"
                                    } else {
                                        "Bölümü sesli dinle"
                                    }
                                },
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                tint = if (isSpeaking) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                contentDescription = null,
                            )
                        }
                        IconButton(
                            onClick = { isFocusMode = true },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Odak yazma modunu aç" },
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = null)
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = "Diğer yazma araçları" },
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Dosyadan Metin Ekle") },
                                    leadingIcon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        appendDocumentLauncher.launch(arrayOf("*/*"))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Evren Notlarım (${storyNotes.size})") },
                                    leadingIcon = { Icon(Icons.Rounded.AutoStories, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showNotesSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Anlık Görüntü Al") },
                                    leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showSnapshotDialog = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Geçmiş Sürümler (${snapshots.size})") },
                                    leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showSnapshotsSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Kitap Gibi Önizle") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showPreviewSheet = true
                                    },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                loadError != null -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = loadError.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .let { if (isFocusMode) it.statusBarsPadding().padding(top = 56.dp) else it }
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                    ) {
                        if (!isFocusMode) {
                            BasicTextField(
                                value = titleText,
                                onValueChange = { titleText = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = FontFamily.Serif,
                                    color = MaterialTheme.colorScheme.onBackground,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                decorationBox = { inner ->
                                    Box {
                                        if (titleText.isEmpty()) {
                                            Text(
                                                text = "Bölüm başlığı",
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontFamily = FontFamily.Serif,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Bölüm başlığı alanı" },
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        BasicTextField(
                            value = fieldValue,
                            onValueChange = { updated ->
                                val textChanged = updated.text != fieldValue.text
                                fieldValue = updated
                                if (textChanged) {
                                    historyStack.push(updated.text)
                                    canUndo = historyStack.canUndo
                                    canRedo = historyStack.canRedo
                                }
                            },
                            textStyle = bodyStyle,
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { inner ->
                                Box(modifier = Modifier.heightIn(min = 380.dp)) {
                                    if (fieldValue.text.isEmpty()) {
                                        Text(
                                            text = "Hikâyen burada başlıyor…",
                                            style = bodyStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Bölüm metin editörü" },
                        )
                    }

                    // Bottom live metrics + formatting toolbar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (!isFocusMode) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = WritingMetrics.formatCompact(metrics),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${metrics.paragraphs} paragraf",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                FormatTextChip(
                                    label = "B",
                                    fontWeight = FontWeight.ExtraBold,
                                    accessibilityLabel = "Kalın biçimlendir",
                                    onClick = { applyFormat(MarkdownTextFormatter::toggleBold) },
                                )
                                FormatTextChip(
                                    label = "I",
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.SemiBold,
                                    accessibilityLabel = "İtalik biçimlendir",
                                    onClick = { applyFormat(MarkdownTextFormatter::toggleItalic) },
                                )
                                FormatTextChip(
                                    label = "H",
                                    fontWeight = FontWeight.Bold,
                                    accessibilityLabel = "Alt başlık ekle veya kaldır",
                                    onClick = { applyFormat(MarkdownTextFormatter::toggleHeading) },
                                )
                                FormatTextChip(
                                    label = "“ ”",
                                    fontWeight = FontWeight.SemiBold,
                                    accessibilityLabel = "Türkçe tırnak içine al",
                                    onClick = { applyFormat(MarkdownTextFormatter::wrapTurkishQuotes) },
                                )
                                FormatTextChip(
                                    label = "—",
                                    fontWeight = FontWeight.Bold,
                                    accessibilityLabel = "Konuşma çizgisi ekle",
                                    onClick = { applyFormat(MarkdownTextFormatter::insertDialogueDash) },
                                )
                                IconButton(
                                    onClick = { applyFormat(MarkdownTextFormatter::toggleQuote) },
                                    modifier = Modifier
                                        .size(46.dp)
                                        .semantics { contentDescription = "Alıntı biçimlendir" },
                                ) {
                                    Icon(Icons.Rounded.FormatQuote, contentDescription = null)
                                }
                                IconButton(
                                    onClick = { applyFormat(MarkdownTextFormatter::insertSceneBreak) },
                                    modifier = Modifier
                                        .size(46.dp)
                                        .semantics { contentDescription = "Sahne ayracı ekle" },
                                ) {
                                    Icon(Icons.Rounded.HorizontalRule, contentDescription = null)
                                }
                                IconButton(
                                    onClick = { performUndo() },
                                    enabled = canUndo,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .semantics { contentDescription = "Geri al" },
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null)
                                }
                                IconButton(
                                    onClick = { performRedo() },
                                    enabled = canRedo,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .semantics { contentDescription = "İleri al" },
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = null)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle exit button when Focus Mode hides the top bar
        AnimatedVisibility(
            visible = isFocusMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                tonalElevation = 3.dp,
            ) {
                IconButton(
                    onClick = { isFocusMode = false },
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = "Odak yazma modundan çık" },
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = null)
                }
            }
        }
    }

    // --- Dialog: Create Snapshot ---
    if (showSnapshotDialog) {
        var label by remember {
            mutableStateOf(
                SimpleDateFormat("d MMM HH:mm", Locale("tr", "TR")).format(Date()),
            )
        }
        AlertDialog(
            onDismissRequest = { showSnapshotDialog = false },
            title = { Text("Anlık Görüntü Al") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Bölümün şu anki hali (${metrics.words} kelime) ayrı bir sürüm yedeği olarak saklanacak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Etiket (ör. 2. taslak öncesi)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosenLabel = label
                        showSnapshotDialog = false
                        scope.launch {
                            repository.createSnapshot(chapterId, chosenLabel, fieldValue.text)
                            Toast.makeText(context, "Anlık görüntü kaydedildi.", Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSnapshotDialog = false }) {
                    Text("İptal")
                }
            },
        )
    }

    // --- Sheet: Evren Notlarım ---
    if (showNotesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            val filtered = if (noteFilterCategory == null) {
                storyNotes
            } else {
                storyNotes.filter { StoryNoteCategory.fromStorageName(it.category) == noteFilterCategory }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Evren Notlarım",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    TextButton(onClick = { showCreateNoteDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Not Ekle")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = noteFilterCategory == null,
                        onClick = { noteFilterCategory = null },
                        label = { Text("Tümü") },
                    )
                    StoryNoteCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = noteFilterCategory == cat,
                            onClick = { noteFilterCategory = cat },
                            label = { Text(cat.displayName) },
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (filtered.isEmpty()) {
                        Text(
                            text = "Henüz bu kategoride evren notu yok.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 18.dp),
                        )
                    } else {
                        filtered.forEach { note ->
                            StoryNoteCard(note = note, onClick = {})
                        }
                    }
                }
            }
        }
    }

    if (showCreateNoteDialog) {
        StoryNoteEditorDialog(
            dialogTitle = "Yeni Evren Notu",
            confirmLabel = "Ekle",
            initialNote = null,
            defaultCategory = noteFilterCategory ?: StoryNoteCategory.CHARACTER,
            onDismiss = { showCreateNoteDialog = false },
            onSave = { cat, title, summary, details ->
                showCreateNoteDialog = false
                scope.launch {
                    repository.upsertStoryNote(draftId, null, cat, title, summary, details)
                }
            },
        )
    }

    // --- Sheet: Geçmiş Sürümler (Snapshots) ---
    if (showSnapshotsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSnapshotsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Geçmiş Sürümler",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Geri yüklemeden önce mevcut metnin otomatik bir yedeği alınır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (snapshots.isEmpty()) {
                        Text(
                            text = "Henüz kaydedilmiş bir sürüm yedeği yok.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 18.dp),
                        )
                    } else {
                        snapshots.forEach { snap ->
                            SnapshotCard(
                                snapshot = snap,
                                onRestoreClick = {
                                    scope.launch {
                                        repository.restoreSnapshot(chapterId, snap)
                                        historyStack.push(snap.content)
                                        canUndo = historyStack.canUndo
                                        canRedo = historyStack.canRedo
                                        fieldValue = TextFieldValue(
                                            text = snap.content,
                                            selection = TextRange(snap.content.length),
                                        )
                                        lastSavedContent = snap.content
                                        showSnapshotsSheet = false
                                        Toast.makeText(context, "Sürüm geri yüklendi.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onDeleteClick = {
                                    scope.launch { repository.deleteSnapshot(snap) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // --- Sheet: Kitap Gibi Önizle ---
    if (showPreviewSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPreviewSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = titleText.ifBlank { "Bölüm" },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                val lines = fieldValue.text.replace("\r\n", "\n").split("\n")
                if (fieldValue.text.isBlank()) {
                    Text(
                        text = "Önizlenecek metin henüz yok.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    lines.forEach { raw ->
                        val line = raw.trim()
                        when {
                            line.isEmpty() -> Spacer(modifier = Modifier.height(4.dp))
                            line == "* * *" || line == "---" -> Text(
                                text = "*  *  *",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                            )
                            line.startsWith("## ") -> Text(
                                text = line.removePrefix("## ").trim(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            line.startsWith("> ") -> Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = line.removePrefix("> ").trim(),
                                    style = bodyStyle.copy(fontStyle = FontStyle.Italic),
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                            else -> Text(
                                text = line.replace("**", "").replace("*", ""),
                                style = bodyStyle,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotCard(
    snapshot: ChapterSnapshotEntity,
    onRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val dateLabel = remember(snapshot.createdAt) {
        SimpleDateFormat("d MMM HH:mm", Locale("tr", "TR")).format(Date(snapshot.createdAt))
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = snapshot.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${snapshot.wordCount} kelime • $dateLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (snapshot.content.isNotBlank()) {
                Text(
                    text = snapshot.content.replace("\n", " "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .size(40.dp)
                        .semantics { contentDescription = "Sürümü sil" },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(onClick = onRestoreClick) {
                    Text("Geri Yükle")
                }
            }
        }
    }
}

@Composable
private fun FormatTextChip(
    label: String,
    accessibilityLabel: String,
    onClick: () -> Unit,
    fontWeight: FontWeight = FontWeight.Medium,
    fontStyle: FontStyle = FontStyle.Normal,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .width(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = accessibilityLabel },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = fontWeight,
                fontStyle = fontStyle,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

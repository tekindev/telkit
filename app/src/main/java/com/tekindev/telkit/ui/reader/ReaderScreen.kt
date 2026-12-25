package com.tekindev.telkit.ui.reader

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tekindev.telkit.BuildConfig
import com.tekindev.telkit.data.local.AnnotationEntity
import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.data.preferences.ReaderFontFamily
import com.tekindev.telkit.data.preferences.ReaderFontWeight
import com.tekindev.telkit.data.preferences.ReaderPreferences
import com.tekindev.telkit.data.preferences.ReaderSettings
import com.tekindev.telkit.data.preferences.ReaderTextAlign
import com.tekindev.telkit.data.preferences.ReadingMode
import com.tekindev.telkit.data.preferences.SleepTimerOption
import com.tekindev.telkit.data.preferences.TtsPreferences
import com.tekindev.telkit.data.preferences.TtsSettings
import com.tekindev.telkit.data.repository.BookRepository
import com.tekindev.telkit.data.tts.TelkitTtsController
import com.tekindev.telkit.domain.export.AnnotatedBookExporter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.HighlightColor
import com.tekindev.telkit.domain.model.ParsedBook
import com.tekindev.telkit.domain.reader.BookPage
import com.tekindev.telkit.domain.reader.BookPaginator
import com.tekindev.telkit.domain.reader.ReadingTimeEstimator
import com.tekindev.telkit.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private data class BlockEditTarget(
    val chapterIndex: Int,
    val blockIndex: Int,
    val text: String,
    val existing: AnnotationEntity?,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    bookId: Long,
    repository: BookRepository,
    readerPreferences: ReaderPreferences,
    ttsPreferences: TtsPreferences,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by readerPreferences.settings.collectAsStateWithLifecycle(
        initialValue = ReaderSettings(),
    )
    val ttsSettings by ttsPreferences.settings.collectAsStateWithLifecycle(
        initialValue = TtsSettings(),
    )
    val bookmarks by remember(bookId) { repository.observeBookmarks(bookId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val annotations by remember(bookId) { repository.observeAnnotations(bookId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val isDarkSurface = themeMode == AppThemeMode.DARK || themeMode == AppThemeMode.HIGH_CONTRAST
    val annotationMap = remember(annotations) {
        annotations.associateBy { it.chapterIndex to it.blockIndex }
    }

    var bookEntity by remember(bookId) { mutableStateOf<BookEntity?>(null) }
    var parsedBook by remember(bookId) { mutableStateOf<ParsedBook?>(null) }
    var errorMessage by remember(bookId) { mutableStateOf<String?>(null) }
    var isLoading by remember(bookId) { mutableStateOf(true) }

    var showTocSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<BlockEditTarget?>(null) }
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }

    var pdfOriginalMode by remember(bookId) { mutableStateOf(false) }
    var pdfZoomLevel by remember(bookId) { mutableFloatStateOf(1f) }

    var currentChapterIndex by remember(bookId) { mutableIntStateOf(0) }
    var currentBlockIndex by remember(bookId) { mutableIntStateOf(0) }
    var hasRestoredPosition by remember(bookId) { mutableStateOf(false) }

    // Offline TTS state
    var isTtsActive by remember(bookId) { mutableStateOf(false) }
    var isTtsPaused by remember(bookId) { mutableStateOf(false) }
    var isTtsReady by remember(bookId) { mutableStateOf(false) }
    var ttsChapterIndex by remember(bookId) { mutableIntStateOf(0) }
    var ttsBlockIndex by remember(bookId) { mutableIntStateOf(0) }
    var activeTimerOption by remember(bookId) { mutableStateOf(SleepTimerOption.OFF) }
    var remainingTimerSeconds by remember(bookId) { mutableIntStateOf(0) }

    val latestParsedBook by rememberUpdatedState(parsedBook)
    val latestTtsSettings by rememberUpdatedState(ttsSettings)
    val latestIsTtsActive by rememberUpdatedState(isTtsActive)
    val latestIsTtsPaused by rememberUpdatedState(isTtsPaused)

    val isPdf = bookEntity?.let { BookFormat.fromStorageName(it.format) == BookFormat.PDF } == true

    // Record real reading duration every 15 seconds while the reader is open
    LaunchedEffect(bookEntity?.id) {
        val activeId = bookEntity?.id ?: return@LaunchedEffect
        while (true) {
            delay(15_000L)
            repository.recordReadingTime(activeId, 15L)
        }
    }

    // Countdown sleep timer for TTS
    LaunchedEffect(isTtsActive, isTtsPaused, activeTimerOption) {
        if (!isTtsActive || isTtsPaused || activeTimerOption == SleepTimerOption.OFF) {
            return@LaunchedEffect
        }
        if (remainingTimerSeconds <= 0) {
            remainingTimerSeconds = activeTimerOption.minutes * 60
        }
        while (remainingTimerSeconds > 0 && isTtsActive && !isTtsPaused) {
            delay(1_000L)
            remainingTimerSeconds--
        }
        if (remainingTimerSeconds <= 0 && activeTimerOption != SleepTimerOption.OFF && isTtsActive) {
            isTtsActive = false
            isTtsPaused = false
            activeTimerOption = SleepTimerOption.OFF
            Toast.makeText(context, "Uyku zamanlayıcısı doldu, sesli okuma durduruldu.", Toast.LENGTH_SHORT).show()
        }
    }

    val speakAtLocationRef = remember { mutableStateOf<(Int, Int) -> Unit>({ _, _ -> }) }
    val ttsController = remember(context) {
        TelkitTtsController(
            context = context,
            onReadyChanged = { ready -> isTtsReady = ready },
            onBlockFinished = { utteranceId ->
                if (!latestIsTtsActive || latestIsTtsPaused || !utteranceId.startsWith("blk_")) {
                    return@TelkitTtsController
                }
                val parsed = latestParsedBook ?: return@TelkitTtsController
                val parts = utteranceId.removePrefix("blk_").split("_")
                val chIdx = parts.getOrNull(0)?.toIntOrNull() ?: return@TelkitTtsController
                val blkIdx = parts.getOrNull(1)?.toIntOrNull() ?: return@TelkitTtsController

                val currentChapter = parsed.chapters.getOrNull(chIdx)
                if (currentChapter != null && blkIdx + 1 < currentChapter.blocks.size) {
                    speakAtLocationRef.value(chIdx, blkIdx + 1)
                } else if (chIdx + 1 < parsed.chapters.size) {
                    speakAtLocationRef.value(chIdx + 1, 0)
                } else {
                    isTtsActive = false
                    isTtsPaused = false
                    Toast.makeText(context, "Kitabın sonuna ulaşıldı.", Toast.LENGTH_SHORT).show()
                }
            },
            onError = { err ->
                isTtsActive = false
                isTtsPaused = false
                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            },
        )
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.shutdown() }
    }

    LaunchedEffect(isTtsActive, isTtsPaused) {
        if (!isTtsActive || isTtsPaused) {
            ttsController.stop()
        }
    }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val content = pendingSaveContent ?: return@rememberLauncherForActivityResult
        pendingSaveContent = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("Dosya yazılamadı.")
                }
            }
            val message = if (saved.isSuccess) {
                "Notlu kitap kaydedildi."
            } else {
                saved.exceptionOrNull()?.localizedMessage ?: "Kaydetme başarısız oldu."
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    fun shareExportedFile(fileName: String, content: String, mimeType: String) {
        scope.launch {
            val fileResult = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val file = File(dir, fileName)
                    file.writeText(content, Charsets.UTF_8)
                    file
                }
            }
            fileResult.onSuccess { file ->
                val uri = FileProvider.getUriForFile(
                    context,
                    "${BuildConfig.APPLICATION_ID}.fileprovider",
                    file,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, bookEntity?.title ?: "Telkit")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Notlu kitabı paylaş"))
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Paylaşım dosyası hazırlanamadı.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    LaunchedEffect(bookId) {
        isLoading = true
        errorMessage = null
        val entity = repository.getBookById(bookId)
        if (entity == null) {
            errorMessage = "Kitap bulunamadı."
            isLoading = false
            return@LaunchedEffect
        }
        bookEntity = entity
        currentChapterIndex = entity.currentChapterIndex.coerceAtLeast(0)
        currentBlockIndex = entity.currentBlockIndex.coerceAtLeast(0)

        repository.loadParsedBook(entity)
            .onSuccess { parsed ->
                parsedBook = parsed
                currentChapterIndex = entity.currentChapterIndex.coerceIn(
                    0,
                    (parsed.chapters.size - 1).coerceAtLeast(0),
                )
            }
            .onFailure { err ->
                errorMessage = err.localizedMessage ?: "Kitap açılamadı."
            }
        isLoading = false
    }

    val pages = remember(
        parsedBook,
        settings.fontSizeSp,
        settings.lineHeightMultiplier,
        settings.horizontalMarginDp,
    ) {
        val parsed = parsedBook ?: return@remember emptyList()
        BookPaginator.paginate(
            book = parsed,
            fontSizeSp = settings.fontSizeSp,
            lineHeightMultiplier = settings.lineHeightMultiplier,
            horizontalMarginDp = settings.horizontalMarginDp,
        )
    }

    val pagePagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { pages.size.coerceAtLeast(1) },
    )
    val scrollListState = rememberLazyListState()

    fun jumpTo(chapterIndex: Int, blockIndex: Int) {
        val parsed = parsedBook ?: return
        val safeChapter = chapterIndex.coerceIn(0, (parsed.chapters.size - 1).coerceAtLeast(0))
        currentChapterIndex = safeChapter
        currentBlockIndex = blockIndex.coerceAtLeast(0)
        if (settings.readingMode == ReadingMode.PAGED && pages.isNotEmpty()) {
            val target = BookPaginator.findPageIndex(pages, safeChapter, currentBlockIndex)
            scope.launch { pagePagerState.animateScrollToPage(target) }
        } else {
            scope.launch { scrollListState.scrollToItem(currentBlockIndex) }
        }
    }

    val speakAtLocation: (Int, Int) -> Unit = { chIdx, blkIdx ->
        val parsed = latestParsedBook
        val block = parsed?.chapters?.getOrNull(chIdx)?.blocks?.getOrNull(blkIdx)
        val text = when (block) {
            is ContentBlock.Heading -> block.text
            is ContentBlock.Paragraph -> block.text
            is ContentBlock.Quote -> block.text
            null -> ""
        }
        if (text.isNotBlank()) {
            ttsChapterIndex = chIdx
            ttsBlockIndex = blkIdx
            jumpTo(chIdx, blkIdx)
            val ok = ttsController.speak(
                text = text,
                settings = latestTtsSettings,
                utteranceId = "blk_${chIdx}_${blkIdx}",
            )
            if (!ok) {
                isTtsActive = false
                isTtsPaused = false
                Toast.makeText(context, "Sesli okuma başlatılamadı.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    speakAtLocationRef.value = speakAtLocation

    fun startTtsFromCurrent() {
        if (!isTtsReady) {
            Toast.makeText(context, "Ses motoru hazırlanıyor, lütfen tekrar dene.", Toast.LENGTH_SHORT).show()
            return
        }
        if (pdfOriginalMode) pdfOriginalMode = false
        isTtsActive = true
        isTtsPaused = false
        if (activeTimerOption == SleepTimerOption.OFF && ttsSettings.defaultSleepTimer != SleepTimerOption.OFF) {
            activeTimerOption = ttsSettings.defaultSleepTimer
            remainingTimerSeconds = activeTimerOption.minutes * 60
        }
        speakAtLocation(currentChapterIndex, currentBlockIndex)
    }

    fun stopTts() {
        isTtsActive = false
        isTtsPaused = false
        remainingTimerSeconds = 0
        ttsController.stop()
    }

    LaunchedEffect(pages, hasRestoredPosition) {
        if (pages.isEmpty()) return@LaunchedEffect
        val targetPage = BookPaginator.findPageIndex(
            pages = pages,
            chapterIndex = currentChapterIndex,
            blockIndex = currentBlockIndex,
        )
        if (!hasRestoredPosition) {
            pagePagerState.scrollToPage(targetPage)
            hasRestoredPosition = true
        } else if (pagePagerState.currentPage != targetPage && !isTtsActive) {
            pagePagerState.scrollToPage(targetPage)
        }
    }

    LaunchedEffect(pagePagerState.currentPage, pages, hasRestoredPosition, pdfOriginalMode) {
        if (!hasRestoredPosition || pdfOriginalMode || settings.readingMode != ReadingMode.PAGED) {
            return@LaunchedEffect
        }
        val activePage = pages.getOrNull(pagePagerState.currentPage) ?: return@LaunchedEffect
        val entity = bookEntity ?: return@LaunchedEffect
        val parsed = parsedBook ?: return@LaunchedEffect
        val firstBlockIdx = activePage.blocks.firstOrNull()?.blockIndex ?: 0
        if (!isTtsActive) {
            currentChapterIndex = activePage.chapterIndex
            currentBlockIndex = firstBlockIdx
        }
        repository.updateProgress(
            bookId = entity.id,
            chapterIndex = activePage.chapterIndex,
            blockIndex = firstBlockIdx,
            totalChapters = parsed.chapters.size,
        )
    }

    LaunchedEffect(currentChapterIndex, settings.readingMode, parsedBook, hasRestoredPosition) {
        if (!hasRestoredPosition || pdfOriginalMode || settings.readingMode != ReadingMode.SCROLL || isTtsActive) {
            return@LaunchedEffect
        }
        val entity = bookEntity ?: return@LaunchedEffect
        val parsed = parsedBook ?: return@LaunchedEffect
        scrollListState.scrollToItem(0)
        repository.updateProgress(
            bookId = entity.id,
            chapterIndex = currentChapterIndex,
            blockIndex = 0,
            totalChapters = parsed.chapters.size,
        )
    }

    val pdfHolder = if (isPdf && pdfOriginalMode && bookEntity != null) {
        rememberPdfDocumentHolder(bookEntity!!.filePath)
    } else {
        null
    }
    val pdfPagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { (pdfHolder?.pageCount ?: 1).coerceAtLeast(1) },
    )

    LaunchedEffect(pdfHolder) {
        val holder = pdfHolder ?: return@LaunchedEffect
        if (holder.pageCount > 0) {
            pdfPagerState.scrollToPage(currentChapterIndex.coerceIn(0, holder.pageCount - 1))
        }
    }

    LaunchedEffect(pdfPagerState.currentPage, pdfHolder) {
        val holder = pdfHolder ?: return@LaunchedEffect
        val entity = bookEntity ?: return@LaunchedEffect
        if (holder.pageCount <= 0) return@LaunchedEffect
        repository.updateProgress(
            bookId = entity.id,
            chapterIndex = pdfPagerState.currentPage,
            blockIndex = 0,
            totalChapters = holder.pageCount,
        )
    }

    val isCurrentPositionBookmarked = remember(bookmarks, currentChapterIndex, currentBlockIndex) {
        bookmarks.any {
            it.chapterIndex == currentChapterIndex && it.blockIndex == currentBlockIndex
        }
    }

    val chapterRemainingLabel = remember(parsedBook, currentChapterIndex, currentBlockIndex) {
        val parsed = parsedBook ?: return@remember ""
        val min = ReadingTimeEstimator.estimateChapterRemainingMinutes(parsed, currentChapterIndex, currentBlockIndex)
        "Bu bölüm ${ReadingTimeEstimator.formatDurationTurkish(min)}"
    }

    val bookRemainingLabel = remember(parsedBook, currentChapterIndex, currentBlockIndex) {
        val parsed = parsedBook ?: return@remember ""
        val min = ReadingTimeEstimator.estimateBookRemainingMinutes(parsed, currentChapterIndex, currentBlockIndex)
        "Kitap ${ReadingTimeEstimator.formatDurationTurkish(min)}"
    }

    val activeSubtitle = when {
        pdfOriginalMode && pdfHolder != null && pdfHolder.pageCount > 0 ->
            "Sayfa ${pdfPagerState.currentPage + 1} / ${pdfHolder.pageCount}"
        settings.readingMode == ReadingMode.PAGED && pages.isNotEmpty() ->
            "Sayfa ${pagePagerState.currentPage + 1} / ${pages.size} • $bookRemainingLabel"
        parsedBook != null ->
            "Bölüm ${currentChapterIndex + 1} / ${parsedBook!!.chapters.size} • $bookRemainingLabel"
        else -> ""
    }

    val activeTtsLocation = if (isTtsActive) ttsChapterIndex to ttsBlockIndex else null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = bookEntity?.title ?: "Okuyucu",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (activeSubtitle.isNotBlank()) {
                            Text(
                                text = activeSubtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            stopTts()
                            onBackClick()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Kütüphaneye dön" },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                        )
                    }
                },
                actions = {
                    // Subtle, compact TTS icon as requested
                    if (!pdfOriginalMode && parsedBook != null) {
                        IconButton(
                            onClick = {
                                if (isTtsActive) stopTts() else startTtsFromCurrent()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = if (isTtsActive) {
                                        "Sesli okumayı durdur"
                                    } else {
                                        "Sesli okumayı başlat"
                                    }
                                },
                        ) {
                            Icon(
                                imageVector = if (isTtsActive) {
                                    Icons.Rounded.Stop
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                tint = if (isTtsActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(20.dp),
                                contentDescription = null,
                            )
                        }
                    }

                    if (!pdfOriginalMode && parsedBook != null) {
                        IconButton(
                            onClick = { showSearchSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Kitap içinde ara" },
                        ) {
                            Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                        }
                    }

                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Okuma ve görünüm ayarları" },
                    ) {
                        Icon(imageVector = Icons.Rounded.TextFields, contentDescription = null)
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Diğer seçenekler" },
                        ) {
                            Icon(imageVector = Icons.Rounded.MoreVert, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            if (!pdfOriginalMode && parsedBook != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isCurrentPositionBookmarked) "Yer İmini Kaldır" else "Yer İmi Ekle",
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isCurrentPositionBookmarked) {
                                                Icons.Rounded.Bookmark
                                            } else {
                                                Icons.Rounded.BookmarkBorder
                                            },
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        val entity = bookEntity ?: return@DropdownMenuItem
                                        val chapterTitle = parsedBook?.chapters
                                            ?.getOrNull(currentChapterIndex)?.title
                                            ?: "Bölüm ${currentChapterIndex + 1}"
                                        val label = if (settings.readingMode == ReadingMode.PAGED) {
                                            "Sayfa ${pagePagerState.currentPage + 1} — $chapterTitle"
                                        } else {
                                            chapterTitle
                                        }
                                        scope.launch {
                                            val added = repository.toggleBookmark(
                                                bookId = entity.id,
                                                chapterIndex = currentChapterIndex,
                                                blockIndex = currentBlockIndex,
                                                label = label,
                                            )
                                            Toast.makeText(
                                                context,
                                                if (added) "Yer imi eklendi." else "Yer imi kaldırıldı.",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Notlar ve Yer İmleri (${annotations.size + bookmarks.size})") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Bookmarks, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showNotesSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("İçindekiler") },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showTocSheet = true
                                    },
                                )
                            }
                            if (isPdf) {
                                DropdownMenuItem(
                                    text = {
                                        Text(if (pdfOriginalMode) "Metin Moduna Geç" else "Orijinal PDF Sayfa Modu")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (pdfOriginalMode) {
                                                Icons.Rounded.Description
                                            } else {
                                                Icons.Rounded.PictureAsPdf
                                            },
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (!pdfOriginalMode) stopTts()
                                        pdfOriginalMode = !pdfOriginalMode
                                        pdfZoomLevel = 1f
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            if (!isLoading && parsedBook != null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(visible = isTtsActive) {
                        MiniTtsControlBar(
                            isPaused = isTtsPaused,
                            timerOption = activeTimerOption,
                            remainingSeconds = remainingTimerSeconds,
                            onTogglePlayPause = {
                                if (isTtsPaused) {
                                    isTtsPaused = false
                                    speakAtLocation(ttsChapterIndex, ttsBlockIndex)
                                } else {
                                    isTtsPaused = true
                                }
                            },
                            onCycleSleepTimer = {
                                val next = activeTimerOption.next()
                                activeTimerOption = next
                                remainingTimerSeconds = next.minutes * 60
                            },
                            onStop = { stopTts() },
                        )
                    }

                    ReaderBottomBar(
                        isPdfOriginal = pdfOriginalMode && pdfHolder != null,
                        pdfZoomLevel = pdfZoomLevel,
                        onPdfZoomOut = { pdfZoomLevel = (pdfZoomLevel - 0.4f).coerceAtLeast(1f) },
                        onPdfZoomIn = { pdfZoomLevel = (pdfZoomLevel + 0.4f).coerceAtMost(3.5f) },
                        readingMode = settings.readingMode,
                        chapterRemainingLabel = chapterRemainingLabel,
                        currentIndex = when {
                            pdfOriginalMode && pdfHolder != null -> pdfPagerState.currentPage
                            settings.readingMode == ReadingMode.PAGED -> pagePagerState.currentPage
                            else -> currentChapterIndex
                        },
                        totalCount = when {
                            pdfOriginalMode && pdfHolder != null -> pdfHolder.pageCount.coerceAtLeast(1)
                            settings.readingMode == ReadingMode.PAGED -> pages.size.coerceAtLeast(1)
                            else -> parsedBook!!.chapters.size.coerceAtLeast(1)
                        },
                        onPrevious = {
                            scope.launch {
                                when {
                                    pdfOriginalMode && pdfHolder != null -> {
                                        if (pdfPagerState.currentPage > 0) {
                                            pdfPagerState.animateScrollToPage(pdfPagerState.currentPage - 1)
                                        }
                                    }
                                    settings.readingMode == ReadingMode.PAGED -> {
                                        if (pagePagerState.currentPage > 0) {
                                            pagePagerState.animateScrollToPage(pagePagerState.currentPage - 1)
                                        }
                                    }
                                    else -> {
                                        if (currentChapterIndex > 0) currentChapterIndex--
                                    }
                                }
                            }
                        },
                        onNext = {
                            scope.launch {
                                when {
                                    pdfOriginalMode && pdfHolder != null -> {
                                        if (pdfPagerState.currentPage < pdfHolder.pageCount - 1) {
                                            pdfPagerState.animateScrollToPage(pdfPagerState.currentPage + 1)
                                        }
                                    }
                                    settings.readingMode == ReadingMode.PAGED -> {
                                        if (pagePagerState.currentPage < pages.size - 1) {
                                            pagePagerState.animateScrollToPage(pagePagerState.currentPage + 1)
                                        }
                                    }
                                    else -> {
                                        if (currentChapterIndex < parsedBook!!.chapters.size - 1) {
                                            currentChapterIndex++
                                        }
                                    }
                                }
                            }
                        },
                        onSeekTo = { target ->
                            scope.launch {
                                when {
                                    pdfOriginalMode && pdfHolder != null ->
                                        pdfPagerState.scrollToPage(
                                            target.coerceIn(0, (pdfHolder.pageCount - 1).coerceAtLeast(0)),
                                        )
                                    settings.readingMode == ReadingMode.PAGED ->
                                        pagePagerState.scrollToPage(
                                            target.coerceIn(0, (pages.size - 1).coerceAtLeast(0)),
                                        )
                                    else ->
                                        currentChapterIndex = target.coerceIn(
                                            0,
                                            (parsedBook!!.chapters.size - 1).coerceAtLeast(0),
                                        )
                                }
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
        ) {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Kitap hazırlanıyor…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                errorMessage != null -> {
                    Text(
                        text = errorMessage ?: "Bir hata oluştu.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                    )
                }
                pdfOriginalMode && pdfHolder != null -> {
                    PdfOriginalPager(
                        holder = pdfHolder,
                        pagerState = pdfPagerState,
                        themeMode = themeMode,
                        zoomLevel = pdfZoomLevel,
                        onZoomChange = { pdfZoomLevel = it },
                    )
                }
                settings.readingMode == ReadingMode.PAGED && pages.isNotEmpty() -> {
                    HorizontalPager(
                        state = pagePagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { pageIdx ->
                        val page = pages[pageIdx]
                        PagedBookLeaf(
                            page = page,
                            totalPages = pages.size,
                            settings = settings,
                            isDarkSurface = isDarkSurface,
                            annotationMap = annotationMap,
                            activeTtsLocation = activeTtsLocation,
                            onAnnotateBlock = { chIdx, blkIdx, text, existing ->
                                editTarget = BlockEditTarget(chIdx, blkIdx, text, existing)
                            },
                        )
                    }
                }
                parsedBook != null -> {
                    val chapter = parsedBook!!.chapters.getOrNull(currentChapterIndex)
                    if (chapter != null) {
                        LazyColumn(
                            state = scrollListState,
                            contentPadding = PaddingValues(
                                horizontal = settings.horizontalMarginDp.dp,
                                vertical = 22.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacingDp.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(items = chapter.blocks) { blkIdx, block ->
                                val existing = annotationMap[chapter.index to blkIdx]
                                val isSpoken = activeTtsLocation == (chapter.index to blkIdx)
                                ReaderBlockView(
                                    block = block,
                                    settings = settings,
                                    annotation = existing,
                                    isDarkSurface = isDarkSurface,
                                    isCurrentlySpoken = isSpoken,
                                    onTapForAnnotation = { text ->
                                        editTarget = BlockEditTarget(chapter.index, blkIdx, text, existing)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Paragraph Highlight & Note Dialog
    editTarget?.let { target ->
        AnnotationEditorDialog(
            paragraphText = target.text,
            existing = target.existing,
            onDismiss = { editTarget = null },
            onSave = { noteText, color ->
                val entity = bookEntity
                editTarget = null
                if (entity != null) {
                    scope.launch {
                        repository.upsertBlockAnnotation(
                            bookId = entity.id,
                            chapterIndex = target.chapterIndex,
                            blockIndex = target.blockIndex,
                            blockText = target.text,
                            noteText = noteText,
                            color = color,
                            existingId = target.existing?.id,
                        )
                        Toast.makeText(context, "Kaydedildi.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDelete = target.existing?.let { existingAnn ->
                {
                    editTarget = null
                    scope.launch {
                        repository.deleteAnnotation(existingAnn)
                        Toast.makeText(context, "Vurgu silindi.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }

    // In-book Search Sheet
    if (showSearchSheet && parsedBook != null) {
        InBookSearchSheet(
            book = parsedBook!!,
            onJumpTo = { chIdx, blkIdx -> jumpTo(chIdx, blkIdx) },
            onDismiss = { showSearchSheet = false },
        )
    }

    // Notes & Bookmarks Sheet
    if (showNotesSheet && parsedBook != null) {
        NotesAndBookmarksSheet(
            annotations = annotations,
            bookmarks = bookmarks,
            chapterTitleFor = { chIdx ->
                parsedBook?.chapters?.getOrNull(chIdx)?.title ?: "Bölüm ${chIdx + 1}"
            },
            onJumpTo = { chIdx, blkIdx -> jumpTo(chIdx, blkIdx) },
            onDeleteAnnotation = { ann -> scope.launch { repository.deleteAnnotation(ann) } },
            onDeleteBookmark = { bm -> scope.launch { repository.deleteBookmark(bm) } },
            onOpenExportClick = { showExportDialog = true },
            onDismiss = { showNotesSheet = false },
        )
    }

    // Export & Share Annotated Book Dialog
    if (showExportDialog && parsedBook != null) {
        val parsed = parsedBook!!
        ExportAnnotatedBookDialog(
            annotationCount = annotations.size,
            bookmarkCount = bookmarks.size,
            onShareHtml = {
                val html = AnnotatedBookExporter.exportAsHtml(parsed, annotations, bookmarks)
                val fileName = AnnotatedBookExporter.suggestedFileName(parsed.title, "html")
                shareExportedFile(fileName, html, "text/html")
            },
            onSaveHtml = {
                pendingSaveContent = AnnotatedBookExporter.exportAsHtml(parsed, annotations, bookmarks)
                saveDocumentLauncher.launch(AnnotatedBookExporter.suggestedFileName(parsed.title, "html"))
            },
            onShareMarkdown = {
                val md = AnnotatedBookExporter.exportAsMarkdown(parsed, annotations, bookmarks)
                val fileName = AnnotatedBookExporter.suggestedFileName(parsed.title, "md")
                shareExportedFile(fileName, md, "text/markdown")
            },
            onSaveMarkdown = {
                pendingSaveContent = AnnotatedBookExporter.exportAsMarkdown(parsed, annotations, bookmarks)
                saveDocumentLauncher.launch(AnnotatedBookExporter.suggestedFileName(parsed.title, "md"))
            },
            onDismiss = { showExportDialog = false },
        )
    }

    // Table of Contents Sheet
    if (showTocSheet && parsedBook != null) {
        ModalBottomSheet(
            onDismissRequest = { showTocSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                Text(
                    text = "İçindekiler",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .semantics { heading() },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                ) {
                    items(items = parsedBook!!.chapters, key = { it.index }) { ch ->
                        val selected = ch.index == currentChapterIndex
                        val chMin = ReadingTimeEstimator.estimateMinutes(
                            ReadingTimeEstimator.countWords(ch.blocks),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    showTocSheet = false
                                    jumpTo(ch.index, 0)
                                }
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                )
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = ReadingTimeEstimator.formatDurationTurkish(chMin),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Aktif bölüm",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        }
    }

    // Reader Settings ("Aa") Sheet
    if (showSettingsSheet) {
        ReaderSettingsSheet(
            settings = settings,
            themeMode = themeMode,
            isPdfOriginal = pdfOriginalMode,
            onDismiss = { showSettingsSheet = false },
            onFontSizeChange = { sp -> scope.launch { readerPreferences.setFontSize(sp) } },
            onLineHeightChange = { lh -> scope.launch { readerPreferences.setLineHeight(lh) } },
            onParagraphSpacingChange = { dp -> scope.launch { readerPreferences.setParagraphSpacing(dp) } },
            onMarginChange = { dp -> scope.launch { readerPreferences.setHorizontalMargin(dp) } },
            onFontFamilyChange = { fam -> scope.launch { readerPreferences.setFontFamily(fam) } },
            onFontWeightChange = { w -> scope.launch { readerPreferences.setFontWeight(w) } },
            onTextAlignChange = { a -> scope.launch { readerPreferences.setTextAlign(a) } },
            onReadingModeChange = { mode -> scope.launch { readerPreferences.setReadingMode(mode) } },
            onThemeModeChange = onThemeModeChange,
        )
    }
}

@Composable
private fun MiniTtsControlBar(
    isPaused: Boolean,
    timerOption: SleepTimerOption,
    remainingSeconds: Int,
    onTogglePlayPause: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onStop: () -> Unit,
) {
    val timerLabel = if (timerOption == SleepTimerOption.OFF) {
        "Uyku"
    } else {
        val m = remainingSeconds / 60
        val s = remainingSeconds % 60
        "%02d:%02d".format(m, s)
    }

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = if (isPaused) "Devam et" else "Duraklat" },
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = if (isPaused) "Duraklatıldı" else "Okunuyor…",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onCycleSleepTimer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Uyku zamanlayıcısı: ${timerOption.displayName}"
                        },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(timerLabel)
                }
                IconButton(
                    onClick = onStop,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Sesli okumayı kapat" },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun PagedBookLeaf(
    page: BookPage,
    totalPages: Int,
    settings: ReaderSettings,
    isDarkSurface: Boolean,
    annotationMap: Map<Pair<Int, Int>, AnnotationEntity>,
    activeTtsLocation: Pair<Int, Int>?,
    onAnnotateBlock: (chapterIndex: Int, blockIndex: Int, text: String, existing: AnnotationEntity?) -> Unit,
) {
    val percent = (((page.pageIndex + 1).toFloat() / totalPages.coerceAtLeast(1)) * 100f)
        .toInt()
        .coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = settings.horizontalMarginDp.dp),
    ) {
        Text(
            text = page.chapterTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 6.dp),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacingDp.dp),
        ) {
            page.blocks.forEach { indexed ->
                val existing = annotationMap[page.chapterIndex to indexed.blockIndex]
                val isSpoken = activeTtsLocation == (page.chapterIndex to indexed.blockIndex)
                ReaderBlockView(
                    block = indexed.block,
                    settings = settings,
                    annotation = existing,
                    isDarkSurface = isDarkSurface,
                    isCurrentlySpoken = isSpoken,
                    onTapForAnnotation = { text ->
                        onAnnotateBlock(page.chapterIndex, indexed.blockIndex, text, existing)
                    },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Sayfa ${page.pageIndex + 1} / $totalPages",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
            Text(
                text = "%$percent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
        }
    }
}

@Composable
private fun ReaderBottomBar(
    isPdfOriginal: Boolean,
    pdfZoomLevel: Float,
    onPdfZoomOut: () -> Unit,
    onPdfZoomIn: () -> Unit,
    readingMode: ReadingMode,
    chapterRemainingLabel: String,
    currentIndex: Int,
    totalCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Int) -> Unit,
) {
    val safeTotal = totalCount.coerceAtLeast(1)
    val unitLabel = when {
        isPdfOriginal || readingMode == ReadingMode.PAGED -> "Sayfa"
        else -> "Bölüm"
    }
    val progressPercent = (((currentIndex + 1).toFloat() / safeTotal) * 100f)
        .toInt()
        .coerceIn(0, 100)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (safeTotal > 1) {
                Slider(
                    value = currentIndex.toFloat(),
                    onValueChange = { onSeekTo(it.roundToInt()) },
                    valueRange = 0f..(safeTotal - 1).toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(30.dp)
                        .semantics {
                            contentDescription = "$unitLabel konumu: ${currentIndex + 1} / $safeTotal"
                        },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = onPrevious,
                    enabled = currentIndex > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Önceki $unitLabel" },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Önceki")
                }

                AnimatedVisibility(
                    visible = isPdfOriginal,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onPdfZoomOut,
                            enabled = pdfZoomLevel > 1.05f,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "PDF uzaklaştır" },
                        ) {
                            Icon(imageVector = Icons.Rounded.ZoomOut, contentDescription = null)
                        }
                        Text(
                            text = "${(pdfZoomLevel * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        IconButton(
                            onClick = onPdfZoomIn,
                            enabled = pdfZoomLevel < 3.4f,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "PDF yakınlaştır" },
                        ) {
                            Icon(imageVector = Icons.Rounded.ZoomIn, contentDescription = null)
                        }
                    }
                }

                if (!isPdfOriginal) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${currentIndex + 1} / $safeTotal • %$progressPercent",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (chapterRemainingLabel.isNotBlank()) {
                            Text(
                                text = chapterRemainingLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onNext,
                    enabled = currentIndex < safeTotal - 1,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Sonraki $unitLabel" },
                ) {
                    Text("Sonraki")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReaderSettingsSheet(
    settings: ReaderSettings,
    themeMode: AppThemeMode,
    isPdfOriginal: Boolean,
    onDismiss: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onMarginChange: (Int) -> Unit,
    onFontFamilyChange: (ReaderFontFamily) -> Unit,
    onFontWeightChange: (ReaderFontWeight) -> Unit,
    onTextAlignChange: (ReaderTextAlign) -> Unit,
    onReadingModeChange: (ReadingMode) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Okuma ve Görünüm Ayarları",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Tema", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == themeMode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.displayName) },
                        )
                    }
                }
            }

            if (!isPdfOriginal) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Okuma Modu", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReadingMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == settings.readingMode,
                                onClick = { onReadingModeChange(mode) },
                                label = { Text(mode.displayName) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "Yazı Boyutu", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${settings.fontSizeSp.roundToInt()} pt",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { onFontSizeChange(settings.fontSizeSp - 2f) },
                            enabled = settings.fontSizeSp > ReaderPreferences.MIN_FONT_SIZE,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Yazı boyutunu küçült" },
                        ) {
                            Icon(imageVector = Icons.Rounded.Remove, contentDescription = null)
                        }
                        Slider(
                            value = settings.fontSizeSp,
                            onValueChange = onFontSizeChange,
                            valueRange = ReaderPreferences.MIN_FONT_SIZE..ReaderPreferences.MAX_FONT_SIZE,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onFontSizeChange(settings.fontSizeSp + 2f) },
                            enabled = settings.fontSizeSp < ReaderPreferences.MAX_FONT_SIZE,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Yazı boyutunu büyüt" },
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = "Satır Aralığı", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "%.1f×".format(settings.lineHeightMultiplier),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = settings.lineHeightMultiplier,
                        onValueChange = onLineHeightChange,
                        valueRange = ReaderPreferences.MIN_LINE_HEIGHT..ReaderPreferences.MAX_LINE_HEIGHT,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = "Paragraf Boşluğu", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${settings.paragraphSpacingDp} dp",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Slider(
                        value = settings.paragraphSpacingDp.toFloat(),
                        onValueChange = { onParagraphSpacingChange(it.roundToInt()) },
                        valueRange = ReaderPreferences.MIN_PARAGRAPH_SPACING.toFloat()..
                            ReaderPreferences.MAX_PARAGRAPH_SPACING.toFloat(),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Yazı Tipi", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReaderFontFamily.entries.forEach { family ->
                            FilterChip(
                                selected = family == settings.fontFamily,
                                onClick = { onFontFamilyChange(family) },
                                label = { Text(family.displayName) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Yazı Kalınlığı", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReaderFontWeight.entries.forEach { weight ->
                            FilterChip(
                                selected = weight == settings.fontWeight,
                                onClick = { onFontWeightChange(weight) },
                                label = { Text(weight.displayName) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Metin Hizalama", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReaderTextAlign.entries.forEach { align ->
                            FilterChip(
                                selected = align == settings.textAlign,
                                onClick = { onTextAlignChange(align) },
                                label = { Text(align.displayName) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Kenar Boşluğu", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(12 to "Dar", 22 to "Orta", 34 to "Geniş").forEach { (dp, label) ->
                            FilterChip(
                                selected = abs(settings.horizontalMarginDp - dp) <= 4,
                                onClick = { onMarginChange(dp) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderBlockView(
    block: ContentBlock,
    settings: ReaderSettings,
    annotation: AnnotationEntity?,
    isDarkSurface: Boolean,
    isCurrentlySpoken: Boolean,
    onTapForAnnotation: (String) -> Unit,
) {
    val bodyFontSize = settings.fontSizeSp.sp
    val bodyLineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp
    val fontFamily = settings.fontFamily.composeFont
    val letterSpacing = settings.letterSpacingSp.sp

    val highlightColor = annotation?.let { HighlightColor.fromName(it.highlightColor) }
    val bgTint = when {
        highlightColor != null -> Color(if (isDarkSurface) highlightColor.darkBgHex else highlightColor.lightBgHex)
        isCurrentlySpoken -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        else -> null
    }

    when (block) {
        is ContentBlock.Heading -> {
            val headingSize = when (block.level) {
                1 -> (settings.fontSizeSp + 8f).sp
                2 -> (settings.fontSizeSp + 4f).sp
                else -> (settings.fontSizeSp + 2f).sp
            }
            Text(
                text = block.text,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = headingSize,
                lineHeight = headingSize * 1.28f,
                letterSpacing = letterSpacing,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(if (isCurrentlySpoken) Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) else Modifier)
                    .padding(top = 8.dp, bottom = 4.dp)
                    .semantics { heading() },
            )
        }
        is ContentBlock.Paragraph -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(if (bgTint != null) Modifier.background(bgTint) else Modifier)
                    .clickable(onClick = { onTapForAnnotation(block.text) })
                    .padding(
                        horizontal = if (bgTint != null) 10.dp else 0.dp,
                        vertical = if (bgTint != null) 8.dp else 2.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = block.text,
                    style = TextStyle(
                        fontFamily = fontFamily,
                        fontWeight = settings.fontWeight.composeWeight,
                        fontSize = bodyFontSize,
                        lineHeight = bodyLineHeight,
                        letterSpacing = letterSpacing,
                        textAlign = settings.textAlign.composeAlign,
                        textIndent = if (settings.firstLineIndent) {
                            TextIndent(firstLine = (settings.fontSizeSp * 1.4f).sp)
                        } else {
                            TextIndent.None
                        },
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (annotation != null && annotation.noteText.isNotBlank() && highlightColor != null) {
                    NoteCallout(
                        color = highlightColor,
                        noteText = annotation.noteText,
                    )
                }
            }
        }
        is ContentBlock.Quote -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = { onTapForAnnotation(block.text) }),
                    shape = RoundedCornerShape(10.dp),
                    color = bgTint ?: MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        highlightColor?.let { Color(it.accentHex).copy(alpha = 0.55f) }
                            ?: if (isCurrentlySpoken) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            },
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .heightIn(min = 24.dp)
                                .clip(CircleShape)
                                .background(
                                    highlightColor?.let { Color(it.accentHex) }
                                        ?: MaterialTheme.colorScheme.primary,
                                ),
                        )
                        Text(
                            text = block.text,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontWeight = settings.fontWeight.composeWeight,
                                fontStyle = FontStyle.Italic,
                                fontSize = (settings.fontSizeSp - 1f).coerceAtLeast(11f).sp,
                                lineHeight = ((settings.fontSizeSp - 1f).coerceAtLeast(11f) * settings.lineHeightMultiplier).sp,
                                letterSpacing = letterSpacing,
                                textAlign = settings.textAlign.composeAlign,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (annotation != null && annotation.noteText.isNotBlank() && highlightColor != null) {
                    NoteCallout(
                        color = highlightColor,
                        noteText = annotation.noteText,
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteCallout(
    color: HighlightColor,
    noteText: String,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, Color(color.accentHex).copy(alpha = 0.5f)),
    ) {
        Text(
            text = "Not (${color.displayName}): $noteText",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

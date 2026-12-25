package com.tekindev.telkit.ui.reader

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.data.preferences.ReaderFontFamily
import com.tekindev.telkit.data.preferences.ReaderFontWeight
import com.tekindev.telkit.data.preferences.ReaderPreferences
import com.tekindev.telkit.data.preferences.ReaderSettings
import com.tekindev.telkit.data.preferences.ReaderTextAlign
import com.tekindev.telkit.data.preferences.ReadingMode
import com.tekindev.telkit.data.repository.BookRepository
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import com.tekindev.telkit.domain.reader.BookPage
import com.tekindev.telkit.domain.reader.BookPaginator
import com.tekindev.telkit.ui.theme.AppThemeMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    bookId: Long,
    repository: BookRepository,
    readerPreferences: ReaderPreferences,
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onBackClick: () -> Unit,
) {
    val settings by readerPreferences.settings.collectAsStateWithLifecycle(
        initialValue = ReaderSettings(),
    )
    val scope = rememberCoroutineScope()

    var bookEntity by remember(bookId) { mutableStateOf<BookEntity?>(null) }
    var parsedBook by remember(bookId) { mutableStateOf<ParsedBook?>(null) }
    var errorMessage by remember(bookId) { mutableStateOf<String?>(null) }
    var isLoading by remember(bookId) { mutableStateOf(true) }

    var showTocSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var pdfOriginalMode by remember(bookId) { mutableStateOf(false) }
    var pdfZoomLevel by remember(bookId) { mutableFloatStateOf(1f) }

    var currentChapterIndex by remember(bookId) { mutableIntStateOf(0) }
    var currentBlockIndex by remember(bookId) { mutableIntStateOf(0) }
    var hasRestoredPosition by remember(bookId) { mutableStateOf(false) }

    val isPdf = bookEntity?.let { BookFormat.fromStorageName(it.format) == BookFormat.PDF } == true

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

    // Restore exact saved position whenever book or pagination finishes loading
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
        } else if (pagePagerState.currentPage != targetPage) {
            pagePagerState.scrollToPage(targetPage)
        }
    }

    // Track and persist page changes in Paged mode
    LaunchedEffect(pagePagerState.currentPage, pages, hasRestoredPosition, pdfOriginalMode) {
        if (!hasRestoredPosition || pdfOriginalMode || settings.readingMode != ReadingMode.PAGED) {
            return@LaunchedEffect
        }
        val activePage = pages.getOrNull(pagePagerState.currentPage) ?: return@LaunchedEffect
        val entity = bookEntity ?: return@LaunchedEffect
        val parsed = parsedBook ?: return@LaunchedEffect
        val firstBlockIdx = activePage.blocks.firstOrNull()?.blockIndex ?: 0
        currentChapterIndex = activePage.chapterIndex
        currentBlockIndex = firstBlockIdx
        repository.updateProgress(
            bookId = entity.id,
            chapterIndex = activePage.chapterIndex,
            blockIndex = firstBlockIdx,
            totalChapters = parsed.chapters.size,
        )
    }

    // Track and persist chapter changes in Scroll mode
    LaunchedEffect(currentChapterIndex, settings.readingMode, parsedBook, hasRestoredPosition) {
        if (!hasRestoredPosition || pdfOriginalMode || settings.readingMode != ReadingMode.SCROLL) {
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

    // Restore and save PDF original page progress
    LaunchedEffect(pdfHolder) {
        val holder = pdfHolder ?: return@LaunchedEffect
        if (holder.pageCount > 0) {
            pdfPagerState.scrollToPage(
                currentChapterIndex.coerceIn(0, holder.pageCount - 1),
            )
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

    val activeSubtitle = when {
        pdfOriginalMode && pdfHolder != null && pdfHolder.pageCount > 0 ->
            "Orijinal PDF • Sayfa ${pdfPagerState.currentPage + 1} / ${pdfHolder.pageCount}"
        settings.readingMode == ReadingMode.PAGED && pages.isNotEmpty() -> {
            val activePage = pages.getOrNull(pagePagerState.currentPage)
            "Sayfa ${pagePagerState.currentPage + 1} / ${pages.size}" +
                (activePage?.chapterTitle?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: "")
        }
        parsedBook != null ->
            "Bölüm ${currentChapterIndex + 1} / ${parsedBook!!.chapters.size}"
        else -> ""
    }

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
                        onClick = onBackClick,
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
                    if (isPdf) {
                        IconButton(
                            onClick = {
                                pdfOriginalMode = !pdfOriginalMode
                                pdfZoomLevel = 1f
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = if (pdfOriginalMode) {
                                        "Metin moduna geç"
                                    } else {
                                        "Orijinal PDF sayfa moduna geç"
                                    }
                                },
                        ) {
                            Icon(
                                imageVector = if (pdfOriginalMode) {
                                    Icons.Rounded.Description
                                } else {
                                    Icons.Rounded.PictureAsPdf
                                },
                                contentDescription = null,
                            )
                        }
                    }
                    if (!pdfOriginalMode && parsedBook != null) {
                        IconButton(
                            onClick = { showTocSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "İçindekiler" },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                contentDescription = null,
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Okuma ve görünüm ayarları" },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextFields,
                            contentDescription = null,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            if (!isLoading && parsedBook != null) {
                ReaderBottomBar(
                    isPdfOriginal = pdfOriginalMode && pdfHolder != null,
                    pdfZoomLevel = pdfZoomLevel,
                    onPdfZoomOut = { pdfZoomLevel = (pdfZoomLevel - 0.4f).coerceAtLeast(1f) },
                    onPdfZoomIn = { pdfZoomLevel = (pdfZoomLevel + 0.4f).coerceAtMost(3.5f) },
                    readingMode = settings.readingMode,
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
                                    pdfPagerState.scrollToPage(target.coerceIn(0, (pdfHolder.pageCount - 1).coerceAtLeast(0)))
                                settings.readingMode == ReadingMode.PAGED ->
                                    pagePagerState.scrollToPage(target.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
                                else ->
                                    currentChapterIndex = target.coerceIn(0, (parsedBook!!.chapters.size - 1).coerceAtLeast(0))
                            }
                        }
                    },
                )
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
                            items(items = chapter.blocks) { block ->
                                ReaderBlockView(block = block, settings = settings)
                            }
                        }
                    }
                }
            }
        }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    showTocSheet = false
                                    currentChapterIndex = ch.index
                                    currentBlockIndex = 0
                                    if (settings.readingMode == ReadingMode.PAGED && pages.isNotEmpty()) {
                                        val target = BookPaginator.findPageIndex(pages, ch.index, 0)
                                        scope.launch { pagePagerState.animateScrollToPage(target) }
                                    }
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
                                modifier = Modifier.weight(1f),
                            )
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
private fun PagedBookLeaf(
    page: BookPage,
    totalPages: Int,
    settings: ReaderSettings,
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
        // Subtle editorial running header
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

        // Scrollable safety container so even very large fonts never clip text
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacingDp.dp),
        ) {
            page.blocks.forEach { indexed ->
                ReaderBlockView(block = indexed.block, settings = settings)
            }
        }

        // Subtle book footer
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

            // Quick page scrubber slider for books with more than 1 page/chapter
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
                    Text(
                        text = "${currentIndex + 1} / $safeTotal • %$progressPercent",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics {
                            contentDescription = "$unitLabel ${currentIndex + 1} bölü $safeTotal, yüzde $progressPercent"
                        },
                    )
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

            // Theme selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tema",
                    style = MaterialTheme.typography.titleMedium,
                )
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
                // Reading Mode
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Okuma Modu",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReadingMode.entries.forEach { mode ->
                            FilterChip(
                                selected = mode == settings.readingMode,
                                onClick = { onReadingModeChange(mode) },
                                label = { Text(mode.displayName) },
                            )
                        }
                    }
                }

                // Font Size
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Yazı Boyutu",
                            style = MaterialTheme.typography.titleMedium,
                        )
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

                // Line Height
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Satır Aralığı",
                            style = MaterialTheme.typography.titleMedium,
                        )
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

                // Paragraph Spacing
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Paragraf Boşluğu",
                            style = MaterialTheme.typography.titleMedium,
                        )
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

                // Font Family
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Yazı Tipi",
                        style = MaterialTheme.typography.titleMedium,
                    )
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

                // Font Weight
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Yazı Kalınlığı",
                        style = MaterialTheme.typography.titleMedium,
                    )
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

                // Text Align
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Metin Hizalama",
                        style = MaterialTheme.typography.titleMedium,
                    )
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

                // Horizontal Margin
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kenar Boşluğu",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val marginOptions = listOf(14 to "Dar", 22 to "Orta", 32 to "Geniş")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        marginOptions.forEach { (dp, label) ->
                            val isSelected = kotlin.math.abs(settings.horizontalMarginDp - dp) <= 4
                            FilterChip(
                                selected = isSelected,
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
) {
    val bodyFontSize = settings.fontSizeSp.sp
    val bodyLineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp
    val fontFamily = settings.fontFamily.composeFont
    val letterSpacing = settings.letterSpacingSp.sp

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
                    .padding(top = 8.dp, bottom = 4.dp)
                    .semantics { heading() },
            )
        }
        is ContentBlock.Paragraph -> {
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
        }
        is ContentBlock.Quote -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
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
                            .background(MaterialTheme.colorScheme.primary),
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
        }
    }
}

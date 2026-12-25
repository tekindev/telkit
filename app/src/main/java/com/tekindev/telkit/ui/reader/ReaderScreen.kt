package com.tekindev.telkit.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.data.repository.BookRepository
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    bookId: Long,
    repository: BookRepository,
    onBackClick: () -> Unit,
) {
    var bookEntity by remember(bookId) { mutableStateOf<BookEntity?>(null) }
    var parsedBook by remember(bookId) { mutableStateOf<ParsedBook?>(null) }
    var errorMessage by remember(bookId) { mutableStateOf<String?>(null) }
    var isLoading by remember(bookId) { mutableStateOf(true) }
    var currentChapterIndex by remember(bookId) { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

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

    LaunchedEffect(currentChapterIndex, parsedBook) {
        val parsed = parsedBook ?: return@LaunchedEffect
        val entity = bookEntity ?: return@LaunchedEffect
        listState.scrollToItem(0)
        repository.updateProgress(
            bookId = entity.id,
            chapterIndex = currentChapterIndex,
            blockIndex = 0,
            totalChapters = parsed.chapters.size,
        )
    }

    val totalChapters = parsedBook?.chapters?.size ?: 1
    val chapter = parsedBook?.chapters?.getOrNull(currentChapterIndex)
    val progressPercent = (((currentChapterIndex + 1).toFloat() / totalChapters.coerceAtLeast(1)) * 100f)
        .toInt()
        .coerceIn(0, 100)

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
                        if (parsedBook != null) {
                            Text(
                                text = "Bölüm ${currentChapterIndex + 1} / $totalChapters",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = "Kütüphaneye dön"
                            },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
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
            if (parsedBook != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(
                                onClick = { if (currentChapterIndex > 0) currentChapterIndex-- },
                                enabled = currentChapterIndex > 0,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        contentDescription = "Önceki bölüm"
                                    },
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Önceki")
                            }

                            Text(
                                text = "%$progressPercent",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics {
                                    contentDescription = "Okuma ilerlemesi yüzde $progressPercent"
                                },
                            )

                            TextButton(
                                onClick = {
                                    if (currentChapterIndex < totalChapters - 1) currentChapterIndex++
                                },
                                enabled = currentChapterIndex < totalChapters - 1,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        contentDescription = "Sonraki bölüm"
                                    },
                            ) {
                                Text("Sonraki")
                                Spacer(modifier = Modifier.width(6.dp))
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
                chapter != null -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(items = chapter.blocks) { block ->
                            ReaderBlockView(block = block)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderBlockView(block: ContentBlock) {
    when (block) {
        is ContentBlock.Heading -> {
            val fontSize = when (block.level) {
                1 -> 26.sp
                2 -> 22.sp
                else -> 19.sp
            }
            Text(
                text = block.text,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = fontSize,
                lineHeight = fontSize * 1.3f,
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
                fontFamily = FontFamily.Serif,
                fontSize = 18.sp,
                lineHeight = 29.sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        is ContentBlock.Quote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .heightIn(min = 24.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
                Text(
                    text = block.text,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 17.sp,
                    lineHeight = 27.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

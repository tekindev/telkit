package com.tekindev.telkit.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.domain.library.LibraryFilter
import com.tekindev.telkit.domain.library.LibrarySort
import com.tekindev.telkit.domain.library.ShelfFilter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.ui.components.BookCoverCard
import com.tekindev.telkit.ui.components.BookCoverPalettes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    books: List<BookEntity>,
    isImporting: Boolean,
    onAddBookClick: () -> Unit,
    onBookClick: (BookEntity) -> Unit,
    onToggleFavorite: (BookEntity) -> Unit,
    onSetShelf: (BookEntity, String) -> Unit,
    onUpdateBookDetails: (
        book: BookEntity,
        newTitle: String,
        newAuthor: String,
        newColorIndex: Int,
        newCoverUri: Uri?,
        removeCustomCover: Boolean,
    ) -> Unit,
    onDeleteBook: (BookEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeShelf by remember { mutableStateOf(ShelfFilter.ALL) }
    var activeFormat by remember { mutableStateOf<BookFormat?>(null) }
    var activeSort by remember { mutableStateOf(LibrarySort.RECENT) }
    var showSortMenu by remember { mutableStateOf(false) }

    var bookForOptions by remember { mutableStateOf<BookEntity?>(null) }
    var bookToEditCover by remember { mutableStateOf<BookEntity?>(null) }
    var bookToDelete by remember { mutableStateOf<BookEntity?>(null) }

    val filteredBooks = remember(books, searchQuery, activeShelf, activeFormat, activeSort) {
        LibraryFilter.apply(
            books = books,
            query = searchQuery,
            shelf = activeShelf,
            format = activeFormat,
            sort = activeSort,
        )
    }

    val isFiltering = searchQuery.isNotBlank() || activeShelf != ShelfFilter.ALL || activeFormat != null

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = "Kütüphane",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    if (books.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) searchQuery = ""
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = if (showSearchBar) {
                                        "Aramayı kapat"
                                    } else {
                                        "Kütüphanede ara"
                                    }
                                },
                        ) {
                            Icon(
                                imageVector = if (showSearchBar) Icons.Rounded.Clear else Icons.Rounded.Search,
                                contentDescription = null,
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showSortMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics { contentDescription = "Kitapları sırala" },
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = null,
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                            ) {
                                LibrarySort.entries.forEach { sortMode ->
                                    DropdownMenuItem(
                                        text = { Text(sortMode.displayName) },
                                        trailingIcon = if (sortMode == activeSort) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null) }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            activeSort = sortMode
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddBookClick,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = if (isImporting) "Ekleniyor…" else "Kitap Ekle",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.semantics {
                    contentDescription = "Cihazdan yeni kitap ekle"
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (books.isEmpty()) {
                EmptyLibraryContent()
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(visible = showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Kitap adı veya yazar ara…") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.semantics {
                                            contentDescription = "Aramayı temizle"
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Clear, contentDescription = null)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }

                    // Shelves & format filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShelfFilter.entries.forEach { shelf ->
                            FilterChip(
                                selected = activeShelf == shelf,
                                onClick = { activeShelf = shelf },
                                label = { Text(shelf.displayName) },
                            )
                        }
                        BookFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = activeFormat == fmt,
                                onClick = {
                                    activeFormat = if (activeFormat == fmt) null else fmt
                                },
                                label = { Text(fmt.label) },
                            )
                        }
                    }

                    if (filteredBooks.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Bu filtreye uyan kitap bulunamadı.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    searchQuery = ""
                                    activeShelf = ShelfFilter.ALL
                                    activeFormat = null
                                },
                            ) {
                                Text("Filtreleri Temizle")
                            }
                        }
                    } else {
                        val recentBook = if (!isFiltering) {
                            filteredBooks.firstOrNull { it.lastOpenedAt != null }
                        } else {
                            null
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 96.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (recentBook != null) {
                                item(
                                    key = "continue_reading_${recentBook.id}",
                                    span = { GridItemSpan(2) },
                                ) {
                                    ContinueReadingCard(
                                        book = recentBook,
                                        onClick = { onBookClick(recentBook) },
                                    )
                                }
                            }
                            items(items = filteredBooks, key = { it.id }) { book ->
                                BookGridItem(
                                    book = book,
                                    onClick = { onBookClick(book) },
                                    onOptionsClick = { bookForOptions = book },
                                )
                            }
                        }
                    }
                }
            }

            if (isImporting) {
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Kitap kütüphaneye ekleniyor…",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }

    // Book options dialog
    bookForOptions?.let { book ->
        val isFinished = book.shelf == BookEntity.SHELF_FINISHED
        AlertDialog(
            onDismissRequest = { bookForOptions = null },
            title = {
                Text(
                    text = book.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${book.author} • ${BookFormat.fromStorageName(book.format).label} • %${book.progressPercent}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            bookForOptions = null
                            onToggleFavorite(book)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = if (book.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (book.isFavorite) "Favorilerden Çıkar" else "Favorilere Ekle")
                    }
                    OutlinedButton(
                        onClick = {
                            bookForOptions = null
                            onSetShelf(
                                book,
                                if (isFinished) BookEntity.SHELF_READING else BookEntity.SHELF_FINISHED,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isFinished) "Okuyorum Rafına Taşı" else "Bittiler Rafına Taşı")
                    }
                    OutlinedButton(
                        onClick = {
                            bookForOptions = null
                            bookToEditCover = book
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kapağı ve Bilgileri Düzenle")
                    }
                    OutlinedButton(
                        onClick = {
                            bookForOptions = null
                            bookToDelete = book
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kütüphaneden Sil")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { bookForOptions = null }) {
                    Text("Kapat")
                }
            },
        )
    }

    // Enhanced cover & metadata editor dialog
    bookToEditCover?.let { book ->
        EditCoverDialog(
            book = book,
            onDismiss = { bookToEditCover = null },
            onSave = { newTitle, newAuthor, newColorIndex, newCoverUri, removeCustomCover ->
                onUpdateBookDetails(book, newTitle, newAuthor, newColorIndex, newCoverUri, removeCustomCover)
                bookToEditCover = null
            },
        )
    }

    // Confirm delete dialog
    bookToDelete?.let { book ->
        AlertDialog(
            onDismissRequest = { bookToDelete = null },
            title = { Text("Kitabı Sil") },
            text = {
                Text("\"${book.title}\" kütüphaneden ve uygulama içinden silinsin mi?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteBook(book)
                        bookToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { bookToDelete = null }) {
                    Text("Vazgeç")
                }
            },
        )
    }
}

@Composable
private fun ContinueReadingCard(
    book: BookEntity,
    onClick: () -> Unit,
) {
    val formatLabel = BookFormat.fromStorageName(book.format).label
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "Okumaya devam et: ${book.title}, yüzde ${book.progressPercent} okundu."
            },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BookCoverCard(
                title = book.title,
                author = book.author,
                formatLabel = formatLabel,
                coverPath = book.coverPath,
                coverColorIndex = book.coverColorIndex,
                modifier = Modifier.width(68.dp),
                showFormatBadge = false,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "OKUMAYA DEVAM ET",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { book.progressPercent / 100f },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape),
                    )
                    Text(
                        text = "%${book.progressPercent}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookGridItem(
    book: BookEntity,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit,
) {
    val formatLabel = BookFormat.fromStorageName(book.format).label
    val isFinished = book.shelf == BookEntity.SHELF_FINISHED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "${book.title}, ${book.author}, $formatLabel formatında, yüzde ${book.progressPercent} okundu" +
                    (if (book.isFavorite) ", favorilerde" else "") +
                    (if (isFinished) ", bitti" else "") +
                    ". Okumak için dokun."
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box {
            BookCoverCard(
                title = book.title,
                author = book.author,
                formatLabel = formatLabel,
                coverPath = book.coverPath,
                coverColorIndex = book.coverColorIndex,
            )
            if (book.isFavorite) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(26.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            IconButton(
                onClick = onOptionsClick,
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        contentDescription = "${book.title} seçenekleri"
                    },
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LinearProgressIndicator(
                progress = { book.progressPercent / 100f },
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(CircleShape),
            )
            Text(
                text = if (isFinished) "Bitti" else "%${book.progressPercent}",
                style = MaterialTheme.typography.labelMedium,
                color = if (isFinished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (isFinished) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun EditCoverDialog(
    book: BookEntity,
    onDismiss: () -> Unit,
    onSave: (
        newTitle: String,
        newAuthor: String,
        newColorIndex: Int,
        newCoverUri: Uri?,
        removeCustomCover: Boolean,
    ) -> Unit,
) {
    var titleText by remember(book.id) { mutableStateOf(book.title) }
    var authorText by remember(book.id) { mutableStateOf(book.author) }
    var selectedColorIndex by remember(book.id) { mutableIntStateOf(book.coverColorIndex) }
    var pickedCoverUri by remember(book.id) { mutableStateOf<Uri?>(null) }
    var removeCover by remember(book.id) { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pickedCoverUri = uri
            removeCover = false
        }
    }

    val hasImageCover = (!book.coverPath.isNullOrBlank() && !removeCover) || pickedCoverUri != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kapağı ve Bilgileri Düzenle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BookCoverCard(
                    title = titleText.ifBlank { book.title },
                    author = authorText.ifBlank { book.author },
                    formatLabel = BookFormat.fromStorageName(book.format).label,
                    coverPath = if (removeCover || pickedCoverUri != null) null else book.coverPath,
                    coverColorIndex = selectedColorIndex,
                    modifier = Modifier.width(104.dp),
                )

                if (pickedCoverUri != null) {
                    Text(
                        text = "Yeni kapak görseli seçildi (kaydedince uygulanır).",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                }

                OutlinedButton(
                    onClick = { imagePicker.launch(arrayOf("image/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Galeriden Kapak Seç")
                }

                if (hasImageCover) {
                    TextButton(
                        onClick = {
                            pickedCoverUri = null
                            removeCover = true
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tipografik Kapağa Dön")
                    }
                }

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Kitap başlığı") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = authorText,
                    onValueChange = { authorText = it },
                    label = { Text("Yazar") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Tipografik kapak rengi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    BookCoverPalettes.forEachIndexed { index, palette ->
                        val selected = index == selectedColorIndex
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.primary)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape,
                                )
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { selectedColorIndex = index },
                                )
                                .semantics {
                                    contentDescription = "${palette.name} kapak rengi"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = palette.onCover,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(titleText, authorText, selectedColorIndex, pickedCoverUri, removeCover)
                },
                enabled = titleText.isNotBlank(),
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyLibraryContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        EditorialHeroCard()

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Desteklenen Formatlar",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FormatChip(
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    label = "EPUB",
                    description = "EPUB elektronik kitap formatı desteklenir",
                )
                FormatChip(
                    icon = Icons.Rounded.PictureAsPdf,
                    label = "PDF",
                    description = "PDF belgeleri metin ve sayfa modunda desteklenir",
                )
                FormatChip(
                    icon = Icons.Rounded.Description,
                    label = "DOCX",
                    description = "Microsoft Word DOCX belgeleri desteklenir",
                )
                FormatChip(
                    icon = Icons.AutoMirrored.Rounded.TextSnippet,
                    label = "TXT / MD",
                    description = "Düz metin ve Markdown dosyaları desteklenir",
                )
            }
        }

        FeatureHighlightCard(
            icon = Icons.Rounded.AutoStories,
            title = "Konforlu Okuma Deneyimi",
            body = "Tüm kitaplar başlık ve paragraf düzeniyle sunulur; tema, yazı tipi ve sayfa ayarları doğrudan kitabın içine uygulanır.",
        )

        FeatureHighlightCard(
            icon = Icons.Rounded.BookmarkBorder,
            title = "Düzenlenebilir Kapaklar ve Notlar",
            body = "Kapak resmi olmayan PDF, Word ve TXT dosyaları için şık tipografik kapaklar otomatik oluşturulur ve dilediğin gibi düzenlenebilir.",
        )
    }
}

@Composable
private fun EditorialHeroCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    ),
                )
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BookStackIllustration()

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "Kütüphanen henüz boş",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Kitaplarını ekleyerek göz yormayan temalar ve özelleştirilebilir yazı ayarlarıyla okumaya başlayabilirsin.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Text(
                    text = "Başlamak için aşağıdaki Kitap Ekle düğmesine dokun",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BookStackIllustration() {
    Box(
        modifier = Modifier
            .size(width = 164.dp, height = 118.dp)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .size(width = 58.dp, height = 84.dp)
                .offset(x = (-36).dp, y = 6.dp)
                .rotate(-12f),
            shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp),
            color = MaterialTheme.colorScheme.tertiary,
            shadowElevation = 2.dp,
        ) {
            Box(modifier = Modifier.padding(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onTertiary.copy(alpha = 0.55f)),
                )
            }
        }

        Surface(
            modifier = Modifier
                .size(width = 58.dp, height = 84.dp)
                .offset(x = 36.dp, y = 8.dp)
                .rotate(12f),
            shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp),
            color = MaterialTheme.colorScheme.secondary,
            shadowElevation = 2.dp,
        ) {
            Box(modifier = Modifier.padding(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.55f)),
                )
            }
        }

        Surface(
            modifier = Modifier
                .size(width = 74.dp, height = 102.dp)
                .offset(y = (-2).dp),
            shape = RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp, topEnd = 12.dp, bottomEnd = 12.dp),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.45f)),
                )
                Text(
                    text = "T",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.65f)
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.45f)),
                )
            }
        }
    }
}

@Composable
private fun FormatChip(
    icon: ImageVector,
    label: String,
    description: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = description
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun FeatureHighlightCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PaddingValues(16.dp)),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

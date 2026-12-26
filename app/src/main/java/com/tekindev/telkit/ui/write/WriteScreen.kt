package com.tekindev.telkit.ui.write

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tekindev.telkit.data.local.DraftBookEntity
import com.tekindev.telkit.data.local.DraftBookWithStats
import com.tekindev.telkit.domain.writing.WritingGoalSummary
import com.tekindev.telkit.ui.components.BookCoverPalettes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriteScreen(
    draftBooks: List<DraftBookWithStats>,
    goalSummary: WritingGoalSummary,
    isImportingDocument: Boolean = false,
    onImportDocumentClick: () -> Unit,
    onUpdateDailyGoal: (Int) -> Unit,
    onOpenDraftClick: (Long) -> Unit,
    onCreateDraftBook: (
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        synopsis: String,
        coverColorIndex: Int,
        targetWordCount: Int,
    ) -> Unit,
    onUpdateDraftBook: (
        book: DraftBookEntity,
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        synopsis: String,
        coverColorIndex: Int,
        targetWordCount: Int,
    ) -> Unit,
    onDeleteDraftBook: (DraftBookEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showCreateDialog by remember { mutableStateOf(false) }
    var showDailyGoalDialog by remember { mutableStateOf(false) }
    var editingBook by remember { mutableStateOf<DraftBookEntity?>(null) }
    var deletingBook by remember { mutableStateOf<DraftBookEntity?>(null) }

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
                        text = "Yaz",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    IconButton(
                        onClick = onImportDocumentClick,
                        enabled = !isImportingDocument,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = "Word, PDF veya TXT dosyasından kitap aktar"
                            },
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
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
            if (draftBooks.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateDialog = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Yeni Kitap") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.semantics { contentDescription = "Yeni taslak kitap oluştur" },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (isImportingDocument) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (draftBooks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        Text(
                            text = "İlk kitabını yazmaya başla",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "Bölümlerini oluştur, otomatik kayıtla güvenle yaz ve Google Drive cihaz yedeğiyle koruma altına al.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.heightIn(min = 50.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("İlk Kitabını Oluştur")
                        }
                        OutlinedButton(
                            onClick = onImportDocumentClick,
                            enabled = !isImportingDocument,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Word / PDF / TXT Aktar",
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 8.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "daily_goal") {
                        DailyWritingGoalCard(
                            summary = goalSummary,
                            onClick = { showDailyGoalDialog = true },
                        )
                    }
                    items(items = draftBooks, key = { it.book.id }) { item ->
                        DraftBookCard(
                            item = item,
                            onClick = { onOpenDraftClick(item.book.id) },
                            onEditClick = { editingBook = item.book },
                            onDeleteClick = { deletingBook = item.book },
                        )
                    }
                }
            }
        }
    }

    if (showDailyGoalDialog) {
        DailyGoalDialog(
            currentGoal = goalSummary.dailyGoal,
            onDismiss = { showDailyGoalDialog = false },
            onSave = { newGoal ->
                showDailyGoalDialog = false
                onUpdateDailyGoal(newGoal)
            },
        )
    }

    if (showCreateDialog) {
        DraftBookEditorDialog(
            dialogTitle = "Yeni Kitap",
            confirmLabel = "Oluştur",
            initialBook = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, subtitle, author, genre, synopsis, colorIdx, targetWords ->
                showCreateDialog = false
                onCreateDraftBook(title, subtitle, author, genre, synopsis, colorIdx, targetWords)
            },
        )
    }

    editingBook?.let { book ->
        DraftBookEditorDialog(
            dialogTitle = "Kitap Künyesini Düzenle",
            confirmLabel = "Kaydet",
            initialBook = book,
            onDismiss = { editingBook = null },
            onSave = { title, subtitle, author, genre, synopsis, colorIdx, targetWords ->
                editingBook = null
                onUpdateDraftBook(book, title, subtitle, author, genre, synopsis, colorIdx, targetWords)
            },
        )
    }

    deletingBook?.let { book ->
        AlertDialog(
            onDismissRequest = { deletingBook = null },
            title = { Text("Taslak Kitabı Sil") },
            text = {
                Text("\"${book.title}\" ve içindeki tüm bölümler kalıcı olarak silinecek. Devam etmek istiyor musun?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deletingBook = null
                        onDeleteDraftBook(book)
                    },
                ) {
                    Text("Sil", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingBook = null }) {
                    Text("İptal")
                }
            },
        )
    }
}

@Composable
private fun DraftBookCard(
    item: DraftBookWithStats,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val book = item.book
    var showMenu by remember { mutableStateOf(false) }
    val updatedLabel = remember(book.updatedAt) { formatShortDate(book.updatedAt) }
    val progressFraction = if (book.targetWordCount > 0) {
        (item.totalWords.toFloat() / book.targetWordCount.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }
    val summaryDesc = buildString {
        append(book.title)
        if (book.author.isNotBlank()) append(", ${book.author}")
        append(". ${item.chapterCount} bölüm, ${item.totalWords} kelime.")
        if (book.targetWordCount > 0) append(" Hedef ${book.targetWordCount} kelime.")
        append(" Açmak için dokun.")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = false) {
                contentDescription = summaryDesc
            },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Compact mini cover preview (shows rendered cover PNG if saved)
            DraftCoverThumbnail(
                book = book,
                modifier = Modifier
                    .width(66.dp)
                    .height(98.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(book.author.ifBlank { "Yazar" })
                        if (book.genre.isNotBlank()) append(" • ${book.genre}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.chapterCount} bölüm • ${item.totalWords} kelime • $updatedLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (progressFraction != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                        Text(
                            text = "%${(progressFraction * 100).toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "${book.title} için seçenekler" },
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = null)
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Künyeyi Düzenle") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onEditClick()
                        },
                    )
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
fun DraftBookEditorDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialBook: DraftBookEntity?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        synopsis: String,
        coverColorIndex: Int,
        targetWordCount: Int,
    ) -> Unit,
) {
    var title by remember(initialBook) { mutableStateOf(initialBook?.title.orEmpty()) }
    var subtitle by remember(initialBook) { mutableStateOf(initialBook?.subtitle.orEmpty()) }
    var author by remember(initialBook) { mutableStateOf(initialBook?.author.orEmpty()) }
    var genre by remember(initialBook) { mutableStateOf(initialBook?.genre.orEmpty()) }
    var synopsis by remember(initialBook) { mutableStateOf(initialBook?.synopsis.orEmpty()) }
    var targetWordsText by remember(initialBook) {
        mutableStateOf(
            initialBook?.targetWordCount?.takeIf { it > 0 }?.toString().orEmpty(),
        )
    }
    var selectedColor by remember(initialBook) {
        mutableIntStateOf(initialBook?.coverColorIndex?.coerceIn(0, BookCoverPalettes.lastIndex) ?: 0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Kitap Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Alt Başlık (isteğe bağlı)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Yazar Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = genre,
                    onValueChange = { genre = it },
                    label = { Text("Tür (ör. Roman, Şiir, Deneme)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetWordsText,
                    onValueChange = { input -> targetWordsText = input.filter { it.isDigit() } },
                    label = { Text("Hedef Kelime Sayısı (isteğe bağlı)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = synopsis,
                    onValueChange = { synopsis = it },
                    label = { Text("Arka Kapak / Kısa Özet") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Kapak Rengi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    BookCoverPalettes.forEachIndexed { idx, palette ->
                        val isSelected = idx == selectedColor
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.primary)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape,
                                )
                                .clickable(role = Role.RadioButton) { selectedColor = idx }
                                .semantics { contentDescription = "${palette.name} kapak rengi" },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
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
            TextButton(
                onClick = {
                    val targetWords = targetWordsText.toIntOrNull() ?: 0
                    onSave(title, subtitle, author, genre, synopsis, selectedColor, targetWords)
                },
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

internal fun formatShortDate(millis: Long): String {
    val sdf = SimpleDateFormat("d MMM", Locale("tr", "TR"))
    return sdf.format(Date(millis))
}

@Composable
private fun DailyWritingGoalCard(
    summary: WritingGoalSummary,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "Günlük yazma hedefi: Bugün ${summary.todayWords} bölü ${summary.dailyGoal} kelime. " +
                    if (summary.streakDays > 0) "${summary.streakDays} gün seri. " else "" +
                    "Hedefi değiştirmek için dokun."
            },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Günlük Yazma Hedefi",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold,
                )
                if (summary.streakDays > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "${summary.streakDays} gün seri",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bugün ${summary.todayWords} / ${summary.dailyGoal} kelime",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "%${(summary.progressFraction * 100).toInt()}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            LinearProgressIndicator(
                progress = { summary.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
        }
    }
}

@Composable
private fun DailyGoalDialog(
    currentGoal: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var goalText by remember(currentGoal) { mutableStateOf(currentGoal.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Günlük Yazma Hedefi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Her gün yazmayı hedeflediğin kelime sayısını belirle (50 – 10.000).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Günlük Kelime") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val value = (goalText.toIntOrNull() ?: currentGoal).coerceIn(50, 10_000)
                    onSave(value)
                },
                enabled = (goalText.toIntOrNull() ?: 0) >= 50,
            ) {
                Text("Kaydet")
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
internal fun DraftCoverThumbnail(
    book: DraftBookEntity,
    modifier: Modifier = Modifier,
) {
    val coverBitmap = remember(book.coverPath) {
        val path = book.coverPath ?: return@remember null
        val file = File(path)
        if (!file.exists()) return@remember null
        runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
    }
    if (coverBitmap != null) {
        Image(
            bitmap = coverBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        val palette = BookCoverPalettes[book.coverColorIndex.coerceIn(0, BookCoverPalettes.lastIndex)]
        Box(
            modifier = modifier
                .background(Brush.verticalGradient(listOf(palette.primary, palette.secondary)))
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = palette.onCover,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

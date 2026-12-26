package com.tekindev.telkit.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.tekindev.telkit.BuildConfig
import com.tekindev.telkit.data.logging.AppErrorLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tekindev.telkit.data.local.DraftBookEntity
import com.tekindev.telkit.data.local.DraftChapterEntity
import com.tekindev.telkit.data.preferences.ReaderPreferences
import com.tekindev.telkit.data.preferences.ReaderSettings
import com.tekindev.telkit.data.preferences.TtsPreferences
import com.tekindev.telkit.data.preferences.TtsSettings
import com.tekindev.telkit.data.preferences.WritingPreferences
import com.tekindev.telkit.data.repository.BookRepository
import com.tekindev.telkit.data.repository.DraftRepository
import com.tekindev.telkit.domain.backup.BackupSummary
import com.tekindev.telkit.domain.backup.TelkitBackupManager
import com.tekindev.telkit.domain.export.DraftBookExporter
import com.tekindev.telkit.domain.stats.ReadingStatsCalculator
import com.tekindev.telkit.domain.writing.DraftDocumentImporter
import com.tekindev.telkit.domain.writing.WritingStreakCalculator
import com.tekindev.telkit.ui.library.LibraryScreen
import com.tekindev.telkit.ui.reader.ReaderScreen
import com.tekindev.telkit.ui.settings.SettingsScreen
import com.tekindev.telkit.ui.settings.StatsSettingsScreen
import com.tekindev.telkit.ui.settings.ThemeSettingsScreen
import com.tekindev.telkit.ui.settings.TtsSettingsScreen
import com.tekindev.telkit.ui.settings.TypographySettingsScreen
import com.tekindev.telkit.ui.theme.AppThemeMode
import com.tekindev.telkit.ui.write.ChapterEditorScreen
import com.tekindev.telkit.ui.write.CoverStudioScreen
import com.tekindev.telkit.ui.write.DraftDetailScreen
import com.tekindev.telkit.ui.write.WriteScreen
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    LIBRARY("library", "Kütüphane", Icons.Rounded.LocalLibrary),
    WRITE("write", "Yaz", Icons.Rounded.EditNote),
    SETTINGS("settings", "Ayarlar", Icons.Rounded.Settings),
}

private const val THEME_SETTINGS_ROUTE = "settings/theme"
private const val TYPOGRAPHY_SETTINGS_ROUTE = "settings/typography"
private const val TTS_SETTINGS_ROUTE = "settings/tts"
private const val STATS_SETTINGS_ROUTE = "settings/stats"
private const val READER_ROUTE = "reader/{bookId}"
private const val DRAFT_DETAIL_ROUTE = "write/{draftId}"
private const val COVER_STUDIO_ROUTE = "write/{draftId}/cover"
private const val CHAPTER_EDITOR_ROUTE = "write/{draftId}/chapter/{chapterId}"
private const val GITHUB_REPO_URL = "https://github.com/tekindev/telkit"
private const val GITHUB_RELEASES_URL = "https://github.com/tekindev/telkit/releases/latest"

private enum class DraftExportFormat(val extension: String, val mimeType: String, val label: String) {
    EPUB("epub", "application/epub+zip", "EPUB 3"),
    PDF("pdf", "application/pdf", "PDF"),
    MARKDOWN("md", "text/markdown", "Markdown"),
    HTML("html", "text/html", "HTML"),
    TXT("txt", "text/plain", "TXT"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelkitApp(
    themeMode: AppThemeMode,
    incomingBookUri: Uri? = null,
    onIncomingBookUriConsumed: () -> Unit = {},
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val bookRepository = remember(context) { BookRepository(context.applicationContext) }
    val draftRepository = remember(context) { DraftRepository(context.applicationContext) }
    val readerPreferences = remember(context) { ReaderPreferences(context.applicationContext) }
    val ttsPreferences = remember(context) { TtsPreferences(context.applicationContext) }
    val writingPreferences = remember(context) { WritingPreferences(context.applicationContext) }

    val readerSettings by readerPreferences.settings.collectAsStateWithLifecycle(
        initialValue = ReaderSettings(),
    )
    val ttsSettings by ttsPreferences.settings.collectAsStateWithLifecycle(
        initialValue = TtsSettings(),
    )
    val dailyWordGoal by writingPreferences.dailyWordGoal.collectAsStateWithLifecycle(
        initialValue = WritingPreferences.DEFAULT_DAILY_WORD_GOAL,
    )
    val books by bookRepository.observeBooks().collectAsStateWithLifecycle(initialValue = emptyList())
    val draftBooks by draftRepository.observeDraftBooksWithStats()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val writingSessions by draftRepository.observeAllWritingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val readingSessions by bookRepository.observeReadingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val statsSummary = remember(readingSessions, books) {
        ReadingStatsCalculator.calculate(readingSessions, books)
    }
    val writingGoalSummary = remember(writingSessions, dailyWordGoal) {
        WritingStreakCalculator.calculate(writingSessions, dailyWordGoal)
    }

    var isImporting by remember { mutableStateOf(false) }
    var isImportingDraft by remember { mutableStateOf(false) }
    var pendingImportTargetDraftId by remember { mutableStateOf<Long?>(null) }
    var errorLogSizeBytes by remember { mutableStateOf(AppErrorLogger.getLogSizeBytes()) }
    var errorLogPreviewText by remember { mutableStateOf<String?>(null) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreSummary by remember { mutableStateOf<BackupSummary?>(null) }
    var pendingExportDraft by remember { mutableStateOf<Pair<DraftBookEntity, List<DraftChapterEntity>>?>(null) }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TopLevelDestination.LIBRARY.route
    val showBottomBar = currentRoute == TopLevelDestination.LIBRARY.route ||
        currentRoute == TopLevelDestination.WRITE.route ||
        currentRoute == TopLevelDestination.SETTINGS.route

    LaunchedEffect(currentRoute) {
        if (currentRoute == TopLevelDestination.SETTINGS.route) {
            errorLogSizeBytes = AppErrorLogger.getLogSizeBytes()
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure { err ->
            AppErrorLogger.warn(tag = "APP", message = "Harici bağlantı açılamadı (${err.javaClass.simpleName})")
            scope.launch {
                snackbarHostState.showSnackbar("Bağlantı açılamadı.")
            }
        }
    }

    fun openErrorLogPreview() {
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching { AppErrorLogger.buildExportContent(context) }
            }
            errorLogSizeBytes = AppErrorLogger.getLogSizeBytes()
            content
                .onSuccess { errorLogPreviewText = it }
                .onFailure { err ->
                    AppErrorLogger.error(tag = "LOG_MAIL", message = "Hata günlüğü ön izleme hazırlanamadı", throwable = err)
                    snackbarHostState.showSnackbar("Hata günlüğü okunamadı.")
                }
        }
    }

    fun clearErrorLog() {
        scope.launch {
            withContext(Dispatchers.IO) {
                AppErrorLogger.clearLogs()
            }
            errorLogSizeBytes = AppErrorLogger.getLogSizeBytes()
            errorLogPreviewText = null
            snackbarHostState.showSnackbar("Hata günlüğü temizlendi.")
        }
    }

    fun sendErrorLogEmail() {
        errorLogPreviewText = null
        scope.launch {
            val exportResult = withContext(Dispatchers.IO) {
                runCatching { AppErrorLogger.prepareExportFile(context) }
            }
            errorLogSizeBytes = AppErrorLogger.getLogSizeBytes()

            exportResult
                .onSuccess { exportFile ->
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${BuildConfig.APPLICATION_ID}.fileprovider",
                        exportFile,
                    )
                    val subject = "Telkit Hata Günlüğü (v${BuildConfig.VERSION_NAME})"
                    val body = "Merhaba,\n\nTelkit v${BuildConfig.VERSION_NAME} teknik hata günlüğü ektedir. " +
                        "Bu dosyada hiçbir kitap veya belge içeriği bulunmamaktadır.\n"

                    val mailSelector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                    val emailIntent = Intent(Intent.ACTION_SEND).apply {
                        selector = mailSelector
                        putExtra(Intent.EXTRA_EMAIL, arrayOf(AppErrorLogger.SUPPORT_EMAIL))
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, body)
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newRawUri("Telkit Hata Günlüğü", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }

                    val launched = runCatching {
                        context.startActivity(emailIntent)
                    }
                    if (launched.isFailure) {
                        val fallbackErr = launched.exceptionOrNull()
                        if (fallbackErr !is ActivityNotFoundException) {
                            AppErrorLogger.warn(
                                tag = "LOG_MAIL",
                                message = "E-posta seçicisi başarısız, paylaşım ekranına geçiliyor (${fallbackErr?.javaClass?.simpleName})",
                            )
                        }
                        val plainShareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_EMAIL, arrayOf(AppErrorLogger.SUPPORT_EMAIL))
                            putExtra(Intent.EXTRA_SUBJECT, subject)
                            putExtra(Intent.EXTRA_TEXT, body)
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = ClipData.newRawUri("Telkit Hata Günlüğü", uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(plainShareIntent, "Hata günlüğünü e-posta ile gönder"),
                            )
                        }.onFailure { err ->
                            AppErrorLogger.error(tag = "LOG_MAIL", message = "Hata günlüğü paylaşılamadı", throwable = err)
                            snackbarHostState.showSnackbar("E-posta uygulaması açılamadı.")
                        }
                    }
                }
                .onFailure { err ->
                    AppErrorLogger.error(tag = "LOG_MAIL", message = "Hata günlüğü dışa aktarılamadı", throwable = err)
                    snackbarHostState.showSnackbar("Hata günlüğü hazırlanamadı.")
                }
        }
    }

    fun importBookUri(uri: Uri, openImmediately: Boolean) {
        scope.launch {
            isImporting = true
            val result = bookRepository.importBook(uri)
            isImporting = false
            result
                .onSuccess { book ->
                    if (openImmediately) {
                        navController.navigate("reader/${book.id}")
                    } else {
                        snackbarHostState.showSnackbar("\"${book.title}\" kütüphaneye eklendi.")
                    }
                }
                .onFailure { err ->
                    AppErrorLogger.warn(
                        tag = "IMPORT",
                        message = "İçe aktarma başarısız (${err.javaClass.simpleName})",
                    )
                    snackbarHostState.showSnackbar(
                        err.localizedMessage ?: "Kitap eklenirken hata oluştu.",
                    )
                }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            importBookUri(uri, openImmediately = false)
        }
    }

    val importDraftBookLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isImportingDraft = true
                val result = runCatching {
                    val imported = DraftDocumentImporter.importFromUri(context, uri)
                    val newId = draftRepository.createDraftBookFromImport(imported)
                    imported to newId
                }
                isImportingDraft = false
                result
                    .onSuccess { (imported, newId) ->
                        navController.navigate("write/$newId")
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                "\"${imported.title}\" taslak olarak aktarıldı (${imported.chapters.size} bölüm).",
                            )
                        }
                    }
                    .onFailure { err ->
                        AppErrorLogger.warn(
                            tag = "DRAFT_IMPORT",
                            message = "Taslak belge aktarma başarısız (${err.javaClass.simpleName})",
                        )
                        snackbarHostState.showSnackbar(
                            err.localizedMessage ?: "Belge taslağa aktarılamadı.",
                        )
                    }
            }
        }
    }

    val importDraftChaptersLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val targetId = pendingImportTargetDraftId
        pendingImportTargetDraftId = null
        if (uri != null && targetId != null) {
            scope.launch {
                isImportingDraft = true
                val result = runCatching {
                    val imported = DraftDocumentImporter.importFromUri(context, uri)
                    draftRepository.appendImportedChapters(targetId, imported)
                }
                isImportingDraft = false
                result
                    .onSuccess { addedCount ->
                        snackbarHostState.showSnackbar("$addedCount bölüm taslağa eklendi.")
                    }
                    .onFailure { err ->
                        AppErrorLogger.warn(
                            tag = "DRAFT_IMPORT",
                            message = "Bölüm aktarma başarısız (${err.javaClass.simpleName})",
                        )
                        snackbarHostState.showSnackbar(
                            err.localizedMessage ?: "Belge bölüme aktarılamadı.",
                        )
                    }
            }
        }
    }

    fun writeDraftExportToUri(uri: Uri, format: DraftExportFormat, pair: Pair<DraftBookEntity, List<DraftChapterEntity>>) {
        val (draftBook, draftChapters) = pair
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Dosya yazılamadı.")
                    out.use { stream ->
                        when (format) {
                            DraftExportFormat.EPUB -> DraftBookExporter.exportAsEpub(draftBook, draftChapters, stream)
                            DraftExportFormat.PDF -> DraftBookExporter.exportAsPdf(draftBook, draftChapters, stream)
                            DraftExportFormat.MARKDOWN -> stream.write(
                                DraftBookExporter.exportAsMarkdown(draftBook, draftChapters).toByteArray(Charsets.UTF_8),
                            )
                            DraftExportFormat.HTML -> stream.write(
                                DraftBookExporter.exportAsHtml(draftBook, draftChapters).toByteArray(Charsets.UTF_8),
                            )
                            DraftExportFormat.TXT -> stream.write(
                                DraftBookExporter.exportAsTxt(draftBook, draftChapters).toByteArray(Charsets.UTF_8),
                            )
                        }
                    }
                }
            }
            result
                .onSuccess {
                    snackbarHostState.showSnackbar("\"${draftBook.title}\" ${format.label} olarak dışa aktarıldı.")
                }
                .onFailure { err ->
                    AppErrorLogger.error(tag = "EXPORT", message = "Taslak dışa aktarılamadı (${format.name})", throwable = err)
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Dışa aktarma başarısız oldu.")
                }
        }
    }

    val createEpubLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(DraftExportFormat.EPUB.mimeType),
    ) { uri ->
        val pair = pendingExportDraft
        pendingExportDraft = null
        if (uri != null && pair != null) {
            writeDraftExportToUri(uri, DraftExportFormat.EPUB, pair)
        }
    }
    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(DraftExportFormat.PDF.mimeType),
    ) { uri ->
        val pair = pendingExportDraft
        pendingExportDraft = null
        if (uri != null && pair != null) {
            writeDraftExportToUri(uri, DraftExportFormat.PDF, pair)
        }
    }
    val createMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(DraftExportFormat.MARKDOWN.mimeType),
    ) { uri ->
        val pair = pendingExportDraft
        pendingExportDraft = null
        if (uri != null && pair != null) {
            writeDraftExportToUri(uri, DraftExportFormat.MARKDOWN, pair)
        }
    }
    val createHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(DraftExportFormat.HTML.mimeType),
    ) { uri ->
        val pair = pendingExportDraft
        pendingExportDraft = null
        if (uri != null && pair != null) {
            writeDraftExportToUri(uri, DraftExportFormat.HTML, pair)
        }
    }
    val createTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(DraftExportFormat.TXT.mimeType),
    ) { uri ->
        val pair = pendingExportDraft
        pendingExportDraft = null
        if (uri != null && pair != null) {
            writeDraftExportToUri(uri, DraftExportFormat.TXT, pair)
        }
    }

    fun launchDraftExport(format: DraftExportFormat, book: DraftBookEntity, chapters: List<DraftChapterEntity>) {
        pendingExportDraft = book to chapters
        val suggested = DraftBookExporter.suggestedFileName(book.title, format.extension)
        when (format) {
            DraftExportFormat.EPUB -> createEpubLauncher.launch(suggested)
            DraftExportFormat.PDF -> createPdfLauncher.launch(suggested)
            DraftExportFormat.MARKDOWN -> createMarkdownLauncher.launch(suggested)
            DraftExportFormat.HTML -> createHtmlLauncher.launch(suggested)
            DraftExportFormat.TXT -> createTxtLauncher.launch(suggested)
        }
    }

    fun publishDraftToLibrary(book: DraftBookEntity, chapters: List<DraftChapterEntity>) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val tempEpub = DraftBookExporter.prepareTempEpubFile(context, book, chapters)
                    try {
                        bookRepository.importLocalFile(
                            sourceFile = tempEpub,
                            displayName = tempEpub.name,
                        ).getOrThrow()
                    } finally {
                        runCatching { tempEpub.delete() }
                    }
                }
            }
            result
                .onSuccess { imported ->
                    snackbarHostState.showSnackbar("\"${imported.title}\" Telkit kütüphanesine eklendi.")
                }
                .onFailure { err ->
                    AppErrorLogger.error(tag = "PUBLISH", message = "Taslak kütüphaneye eklenemedi", throwable = err)
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Kütüphaneye eklenemedi.")
                }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBackupBusy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = context.contentResolver.openOutputStream(uri)
                            ?: throw IllegalStateException("Yedek dosyası oluşturulamadı.")
                        out.use { stream ->
                            TelkitBackupManager.exportToStream(context, stream)
                        }
                    }
                }
                isBackupBusy = false
                result
                    .onSuccess { summary ->
                        showBackupSheet = false
                        snackbarHostState.showSnackbar(
                            "Yedek kaydedildi (${summary.draftBookCount} taslak, ${summary.chapterCount} bölüm).",
                        )
                    }
                    .onFailure { err ->
                        AppErrorLogger.error(tag = "BACKUP", message = "Yedek oluşturulamadı", throwable = err)
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Yedek oluşturulamadı.")
                    }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isBackupBusy = true
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val input = context.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Yedek dosyası okunamadı.")
                        input.use { stream ->
                            TelkitBackupManager.inspectStream(stream)
                        }
                    }
                }
                isBackupBusy = false
                result
                    .onSuccess { summary ->
                        pendingRestoreUri = uri
                        pendingRestoreSummary = summary
                    }
                    .onFailure { err ->
                        AppErrorLogger.warn(tag = "BACKUP", message = "Yedek dosyası okunamadı (${err.javaClass.simpleName})")
                        snackbarHostState.showSnackbar(
                            err.localizedMessage ?: "Geçerli bir Telkit yedek dosyası seçilemedi.",
                        )
                    }
            }
        }
    }

    fun shareBackupZip() {
        scope.launch {
            isBackupBusy = true
            val result = runCatching {
                TelkitBackupManager.prepareShareableBackupFile(context)
            }
            isBackupBusy = false
            result
                .onSuccess { file ->
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${BuildConfig.APPLICATION_ID}.fileprovider",
                        file,
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Telkit Yedek (${file.name})")
                        clipData = ClipData.newRawUri("Telkit Yedek", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Telkit yedeğini paylaş"),
                        )
                    }.onFailure { err ->
                        AppErrorLogger.error(tag = "BACKUP", message = "Yedek paylaşılamadı", throwable = err)
                        snackbarHostState.showSnackbar("Paylaşım ekranı açılamadı.")
                    }
                }
                .onFailure { err ->
                    AppErrorLogger.error(tag = "BACKUP", message = "Yedek hazırlanamadı", throwable = err)
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Yedek hazırlanamadı.")
                }
        }
    }

    fun confirmRestoreBackup() {
        val uri = pendingRestoreUri ?: return
        pendingRestoreUri = null
        pendingRestoreSummary = null
        scope.launch {
            isBackupBusy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Yedek dosyası okunamadı.")
                    input.use { stream ->
                        TelkitBackupManager.restoreFromStream(context, stream)
                    }
                }
            }
            isBackupBusy = false
            result
                .onSuccess { restored ->
                    showBackupSheet = false
                    snackbarHostState.showSnackbar(
                        "Geri yüklendi: ${restored.draftBookCount} taslak, ${restored.chapterCount} bölüm, ${restored.storyNoteCount} evren notu.",
                    )
                }
                .onFailure { err ->
                    AppErrorLogger.error(tag = "BACKUP", message = "Geri yükleme başarısız", throwable = err)
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Geri yükleme başarısız oldu.")
                }
        }
    }

    LaunchedEffect(incomingBookUri) {
        val uri = incomingBookUri ?: return@LaunchedEffect
        onIncomingBookUriConsumed()
        importBookUri(uri, openImmediately = true)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(text = destination.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = if (showBottomBar) {
                Modifier.padding(bottom = innerPadding.calculateBottomPadding())
            } else {
                Modifier
            },
        ) {
            NavHost(
                navController = navController,
                startDestination = TopLevelDestination.LIBRARY.route,
            ) {
                composable(TopLevelDestination.LIBRARY.route) {
                    LibraryScreen(
                        books = books,
                        isImporting = isImporting,
                        onAddBookClick = {
                            openDocumentLauncher.launch(arrayOf("*/*"))
                        },
                        onBookClick = { book ->
                            navController.navigate("reader/${book.id}")
                        },
                        onToggleFavorite = { book ->
                            scope.launch {
                                bookRepository.toggleFavorite(book.id, !book.isFavorite)
                            }
                        },
                        onSetShelf = { book, shelf ->
                            scope.launch {
                                bookRepository.setShelf(book.id, shelf)
                            }
                        },
                        onUpdateBookDetails = { book, newTitle, newAuthor, newColorIndex, newCoverUri, removeCustomCover ->
                            scope.launch {
                                bookRepository.updateBookDetails(
                                    book = book,
                                    customTitle = newTitle,
                                    customAuthor = newAuthor,
                                    coverColorIndex = newColorIndex,
                                    newCoverUri = newCoverUri,
                                    removeCustomCover = removeCustomCover,
                                ).onSuccess {
                                    snackbarHostState.showSnackbar("Kitap bilgileri güncellendi.")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(
                                        err.localizedMessage ?: "Kapak güncellenemedi.",
                                    )
                                }
                            }
                        },
                        onDeleteBook = { book ->
                            scope.launch {
                                bookRepository.deleteBook(book)
                                snackbarHostState.showSnackbar("\"${book.title}\" silindi.")
                            }
                        },
                    )
                }
                composable(TopLevelDestination.WRITE.route) {
                    WriteScreen(
                        draftBooks = draftBooks,
                        goalSummary = writingGoalSummary,
                        isImportingDocument = isImportingDraft,
                        onImportDocumentClick = {
                            importDraftBookLauncher.launch(arrayOf("*/*"))
                        },
                        onUpdateDailyGoal = { newGoal ->
                            scope.launch { writingPreferences.setDailyWordGoal(newGoal) }
                        },
                        onOpenDraftClick = { draftId ->
                            navController.navigate("write/$draftId")
                        },
                        onCreateDraftBook = { title, subtitle, author, genre, synopsis, colorIdx, targetWords ->
                            scope.launch {
                                val newId = draftRepository.createDraftBook(
                                    title = title,
                                    subtitle = subtitle,
                                    author = author,
                                    genre = genre,
                                    synopsis = synopsis,
                                    coverColorIndex = colorIdx,
                                    targetWordCount = targetWords,
                                )
                                navController.navigate("write/$newId")
                                scope.launch {
                                    snackbarHostState.showSnackbar("\"$title\" oluşturuldu.")
                                }
                            }
                        },
                        onUpdateDraftBook = { book, title, subtitle, author, genre, synopsis, colorIdx, targetWords ->
                            scope.launch {
                                draftRepository.updateDraftBook(
                                    book = book,
                                    title = title,
                                    subtitle = subtitle,
                                    author = author,
                                    genre = genre,
                                    synopsis = synopsis,
                                    coverColorIndex = colorIdx,
                                    targetWordCount = targetWords,
                                )
                                snackbarHostState.showSnackbar("Kitap künyesi güncellendi.")
                            }
                        },
                        onDeleteDraftBook = { book ->
                            scope.launch {
                                draftRepository.deleteDraftBook(book)
                                snackbarHostState.showSnackbar("\"${book.title}\" silindi.")
                            }
                        },
                    )
                }
                composable(
                    route = DRAFT_DETAIL_ROUTE,
                    arguments = listOf(navArgument("draftId") { type = NavType.LongType }),
                ) { entry ->
                    val draftId = entry.arguments?.getLong("draftId") ?: return@composable
                    val book by remember(draftId) { draftRepository.observeDraftBook(draftId) }
                        .collectAsStateWithLifecycle(initialValue = null)
                    val chapters by remember(draftId) { draftRepository.observeChapters(draftId) }
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val storyNotes by remember(draftId) { draftRepository.observeStoryNotes(draftId) }
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    DraftDetailScreen(
                        book = book,
                        chapters = chapters,
                        storyNotes = storyNotes,
                        onBackClick = { navController.popBackStack() },
                        onOpenChapterClick = { chapterId ->
                            navController.navigate("write/$draftId/chapter/$chapterId")
                        },
                        onOpenCoverStudioClick = {
                            navController.navigate("write/$draftId/cover")
                        },
                        onImportChaptersFromFileClick = {
                            pendingImportTargetDraftId = draftId
                            importDraftChaptersLauncher.launch(arrayOf("*/*"))
                        },
                        onPublishToLibraryClick = { draftBook, draftChapters ->
                            publishDraftToLibrary(draftBook, draftChapters)
                        },
                        onExportEpubClick = { draftBook, draftChapters ->
                            launchDraftExport(DraftExportFormat.EPUB, draftBook, draftChapters)
                        },
                        onExportPdfClick = { draftBook, draftChapters ->
                            launchDraftExport(DraftExportFormat.PDF, draftBook, draftChapters)
                        },
                        onExportMarkdownClick = { draftBook, draftChapters ->
                            launchDraftExport(DraftExportFormat.MARKDOWN, draftBook, draftChapters)
                        },
                        onExportHtmlClick = { draftBook, draftChapters ->
                            launchDraftExport(DraftExportFormat.HTML, draftBook, draftChapters)
                        },
                        onExportTxtClick = { draftBook, draftChapters ->
                            launchDraftExport(DraftExportFormat.TXT, draftBook, draftChapters)
                        },
                        onUpdateBook = { entity, title, subtitle, author, genre, synopsis, colorIdx, targetWords ->
                            scope.launch {
                                draftRepository.updateDraftBook(
                                    book = entity,
                                    title = title,
                                    subtitle = subtitle,
                                    author = author,
                                    genre = genre,
                                    synopsis = synopsis,
                                    coverColorIndex = colorIdx,
                                    targetWordCount = targetWords,
                                )
                                snackbarHostState.showSnackbar("Kitap künyesi güncellendi.")
                            }
                        },
                        onAddChapter = { title, summary ->
                            scope.launch {
                                draftRepository.addChapter(draftId, title, summary)
                            }
                        },
                        onUpdateChapterMeta = { chapterId, title, summary, status ->
                            scope.launch {
                                draftRepository.updateChapterMeta(chapterId, title, summary, status)
                            }
                        },
                        onMoveChapter = { chapterId, moveUp ->
                            scope.launch {
                                draftRepository.moveChapter(draftId, chapterId, moveUp)
                            }
                        },
                        onDeleteChapter = { chapter ->
                            scope.launch {
                                draftRepository.deleteChapter(chapter)
                                snackbarHostState.showSnackbar("\"${chapter.title}\" silindi.")
                            }
                        },
                        onUpsertStoryNote = { existingId, category, title, summary, details ->
                            scope.launch {
                                draftRepository.upsertStoryNote(
                                    draftBookId = draftId,
                                    existingId = existingId,
                                    category = category,
                                    title = title,
                                    summary = summary,
                                    details = details,
                                )
                            }
                        },
                        onDeleteStoryNote = { note ->
                            scope.launch {
                                draftRepository.deleteStoryNote(note)
                                snackbarHostState.showSnackbar("\"${note.title}\" silindi.")
                            }
                        },
                    )
                }
                composable(
                    route = COVER_STUDIO_ROUTE,
                    arguments = listOf(navArgument("draftId") { type = NavType.LongType }),
                ) { entry ->
                    val draftId = entry.arguments?.getLong("draftId") ?: return@composable
                    CoverStudioScreen(
                        draftId = draftId,
                        repository = draftRepository,
                        onSaved = { navController.popBackStack() },
                        onBackClick = { navController.popBackStack() },
                    )
                }
                composable(
                    route = CHAPTER_EDITOR_ROUTE,
                    arguments = listOf(
                        navArgument("draftId") { type = NavType.LongType },
                        navArgument("chapterId") { type = NavType.LongType },
                    ),
                ) { entry ->
                    val draftId = entry.arguments?.getLong("draftId") ?: return@composable
                    val chapterId = entry.arguments?.getLong("chapterId") ?: return@composable
                    ChapterEditorScreen(
                        draftId = draftId,
                        chapterId = chapterId,
                        repository = draftRepository,
                        readerSettings = readerSettings,
                        ttsSettings = ttsSettings,
                        onBackClick = { navController.popBackStack() },
                    )
                }
                composable(TopLevelDestination.SETTINGS.route) {
                    SettingsScreen(
                        themeMode = themeMode,
                        readerSettings = readerSettings,
                        ttsSettings = ttsSettings,
                        statsSummary = statsSummary,
                        errorLogSizeLabel = AppErrorLogger.formatSize(errorLogSizeBytes),
                        errorLogPreviewText = errorLogPreviewText,
                        onOpenThemesClick = { navController.navigate(THEME_SETTINGS_ROUTE) },
                        onOpenTypographyClick = { navController.navigate(TYPOGRAPHY_SETTINGS_ROUTE) },
                        onOpenTtsClick = { navController.navigate(TTS_SETTINGS_ROUTE) },
                        onOpenStatsClick = { navController.navigate(STATS_SETTINGS_ROUTE) },
                        onOpenGitHubReleasesClick = { openExternalUrl(GITHUB_RELEASES_URL) },
                        onOpenBackupClick = { showBackupSheet = true },
                        onOpenErrorLogPreviewClick = { openErrorLogPreview() },
                        onDismissErrorLogPreview = { errorLogPreviewText = null },
                        onConfirmSendErrorLogClick = { sendErrorLogEmail() },
                        onClearErrorLogClick = { clearErrorLog() },
                        onOpenGitHubRepoClick = { openExternalUrl(GITHUB_REPO_URL) },
                    )
                }
                composable(THEME_SETTINGS_ROUTE) {
                    ThemeSettingsScreen(
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        onBackClick = { navController.popBackStack() },
                    )
                }
                composable(TYPOGRAPHY_SETTINGS_ROUTE) {
                    TypographySettingsScreen(
                        settings = readerSettings,
                        onFontSizeChange = { sp -> scope.launch { readerPreferences.setFontSize(sp) } },
                        onLineHeightChange = { lh -> scope.launch { readerPreferences.setLineHeight(lh) } },
                        onParagraphSpacingChange = { dp -> scope.launch { readerPreferences.setParagraphSpacing(dp) } },
                        onLetterSpacingChange = { sp -> scope.launch { readerPreferences.setLetterSpacing(sp) } },
                        onMarginChange = { dp -> scope.launch { readerPreferences.setHorizontalMargin(dp) } },
                        onFontFamilyChange = { fam -> scope.launch { readerPreferences.setFontFamily(fam) } },
                        onFontWeightChange = { w -> scope.launch { readerPreferences.setFontWeight(w) } },
                        onTextAlignChange = { a -> scope.launch { readerPreferences.setTextAlign(a) } },
                        onFirstLineIndentChange = { v -> scope.launch { readerPreferences.setFirstLineIndent(v) } },
                        onKeepScreenOnChange = { v -> scope.launch { readerPreferences.setKeepScreenOn(v) } },
                        onReadingModeChange = { m -> scope.launch { readerPreferences.setReadingMode(m) } },
                        onResetClick = { scope.launch { readerPreferences.resetToDefaults() } },
                        onBackClick = { navController.popBackStack() },
                    )
                }
                composable(TTS_SETTINGS_ROUTE) {
                    TtsSettingsScreen(
                        settings = ttsSettings,
                        onPitchChange = { p -> scope.launch { ttsPreferences.setPitchPercent(p) } },
                        onRateChange = { r -> scope.launch { ttsPreferences.setSpeechRate(r) } },
                        onVoiceChange = { v -> scope.launch { ttsPreferences.setVoiceName(v) } },
                        onDefaultTimerChange = { t -> scope.launch { ttsPreferences.setDefaultSleepTimer(t) } },
                        onResetClick = { scope.launch { ttsPreferences.resetToDefaults() } },
                        onBackClick = { navController.popBackStack() },
                    )
                }
                composable(STATS_SETTINGS_ROUTE) {
                    StatsSettingsScreen(
                        stats = statsSummary,
                        onBackClick = { navController.popBackStack() },
                    )
                }
                composable(
                    route = READER_ROUTE,
                    arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
                ) { entry ->
                    val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                    ReaderScreen(
                        bookId = bookId,
                        repository = bookRepository,
                        readerPreferences = readerPreferences,
                        ttsPreferences = ttsPreferences,
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        onBackClick = { navController.popBackStack() },
                    )
                }
            }
        }
    }

    if (showBackupSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!isBackupBusy) showBackupSheet = false },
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
                    text = "Yedekleme ve Geri Yükleme",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Taslak kitapların, bölümlerin, evren notların, anlık görüntülerin, kapak görsellerin ve okuma vurguların tek bir .telkitbackup.zip dosyasında saklanır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isBackupBusy) {
                    Spacer(modifier = Modifier.height(2.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Spacer(modifier = Modifier.height(2.dp))
                BackupSheetOptionRow(
                    icon = Icons.Rounded.Backup,
                    title = "Yedek Oluştur (Google Drive / Cihaz)",
                    subtitle = "Dosya seçicide Google Drive veya klasör seçerek kaydet",
                    enabled = !isBackupBusy,
                    emphasized = true,
                    onClick = { createBackupLauncher.launch(TelkitBackupManager.suggestedFileName()) },
                )
                BackupSheetOptionRow(
                    icon = Icons.Rounded.Share,
                    title = "Yedeği Paylaş",
                    subtitle = "WhatsApp, e-posta, Drive veya bulut uygulamasına gönder",
                    enabled = !isBackupBusy,
                    onClick = { shareBackupZip() },
                )
                BackupSheetOptionRow(
                    icon = Icons.Rounded.CloudDownload,
                    title = "Yedekten Geri Yükle",
                    subtitle = "Mevcut verilerini silmeden yedekteki taslakları ekler",
                    enabled = !isBackupBusy,
                    onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                )
            }
        }
    }

    pendingRestoreSummary?.let { summary ->
        val dateText = remember(summary.createdAt) {
            runCatching {
                SimpleDateFormat("d MMM yyyy HH:mm", Locale("tr", "TR")).format(Date(summary.createdAt))
            }.getOrDefault("")
        }
        AlertDialog(
            onDismissRequest = {
                pendingRestoreUri = null
                pendingRestoreSummary = null
            },
            title = { Text("Yedekten Geri Yükle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (dateText.isNotBlank()) {
                        Text(
                            text = "Yedek tarihi: $dateText",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = buildString {
                            append("• ${summary.draftBookCount} taslak kitap\n")
                            append("• ${summary.chapterCount} bölüm\n")
                            append("• ${summary.storyNoteCount} evren notu\n")
                            append("• ${summary.snapshotCount} anlık görüntü\n")
                            append("• ${summary.coverCount} kapak görseli\n")
                            append("• ${summary.readingAnnotationCount} okuma vurgusu/notu\n")
                            append("• ${summary.readingBookmarkCount} yer imi")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Mevcut kitapların ve taslakların silinmez. Yedekteki taslaklar yeni kopya olarak eklenir, eşleşen okuma notları birleştirilir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmRestoreBackup() }) {
                    Text("Geri Yükle")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        pendingRestoreSummary = null
                    },
                ) {
                    Text("İptal")
                }
            },
        )
    }
}

@Composable
private fun BackupSheetOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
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
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) bgColor else bgColor.copy(alpha = 0.6f),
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

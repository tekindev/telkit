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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tekindev.telkit.data.preferences.ReaderPreferences
import com.tekindev.telkit.data.preferences.ReaderSettings
import com.tekindev.telkit.data.preferences.TtsPreferences
import com.tekindev.telkit.data.preferences.TtsSettings
import com.tekindev.telkit.data.repository.BookRepository
import com.tekindev.telkit.domain.stats.ReadingStatsCalculator
import com.tekindev.telkit.ui.library.LibraryScreen
import com.tekindev.telkit.ui.reader.ReaderScreen
import com.tekindev.telkit.ui.settings.SettingsScreen
import com.tekindev.telkit.ui.settings.StatsSettingsScreen
import com.tekindev.telkit.ui.settings.ThemeSettingsScreen
import com.tekindev.telkit.ui.settings.TtsSettingsScreen
import com.tekindev.telkit.ui.settings.TypographySettingsScreen
import com.tekindev.telkit.ui.theme.AppThemeMode
import kotlinx.coroutines.launch

private enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    LIBRARY("library", "Kütüphane", Icons.Rounded.LocalLibrary),
    SETTINGS("settings", "Ayarlar", Icons.Rounded.Settings),
}

private const val THEME_SETTINGS_ROUTE = "settings/theme"
private const val TYPOGRAPHY_SETTINGS_ROUTE = "settings/typography"
private const val TTS_SETTINGS_ROUTE = "settings/tts"
private const val STATS_SETTINGS_ROUTE = "settings/stats"
private const val READER_ROUTE = "reader/{bookId}"
private const val GITHUB_REPO_URL = "https://github.com/tekindev/telkit"
private const val GITHUB_RELEASES_URL = "https://github.com/tekindev/telkit/releases/latest"

@Composable
fun TelkitApp(
    themeMode: AppThemeMode,
    incomingBookUri: Uri? = null,
    onIncomingBookUriConsumed: () -> Unit = {},
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val bookRepository = remember(context) { BookRepository(context.applicationContext) }
    val readerPreferences = remember(context) { ReaderPreferences(context.applicationContext) }
    val ttsPreferences = remember(context) { TtsPreferences(context.applicationContext) }

    val readerSettings by readerPreferences.settings.collectAsStateWithLifecycle(
        initialValue = ReaderSettings(),
    )
    val ttsSettings by ttsPreferences.settings.collectAsStateWithLifecycle(
        initialValue = TtsSettings(),
    )
    val books by bookRepository.observeBooks().collectAsStateWithLifecycle(initialValue = emptyList())
    val readingSessions by bookRepository.observeReadingSessions()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val statsSummary = remember(readingSessions, books) {
        ReadingStatsCalculator.calculate(readingSessions, books)
    }

    var isImporting by remember { mutableStateOf(false) }
    var errorLogSizeBytes by remember { mutableStateOf(AppErrorLogger.getLogSizeBytes()) }
    var errorLogPreviewText by remember { mutableStateOf<String?>(null) }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TopLevelDestination.LIBRARY.route
    val showBottomBar = currentRoute == TopLevelDestination.LIBRARY.route ||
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
}

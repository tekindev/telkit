package com.tekindev.telkit.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tekindev.telkit.data.repository.BookRepository
import com.tekindev.telkit.data.update.GitHubUpdater
import com.tekindev.telkit.data.update.UpdateCheckResult
import com.tekindev.telkit.ui.library.LibraryScreen
import com.tekindev.telkit.ui.reader.ReaderScreen
import com.tekindev.telkit.ui.settings.SettingsScreen
import com.tekindev.telkit.ui.settings.UpdateUiState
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

private const val READER_ROUTE = "reader/{bookId}"

@Composable
fun TelkitApp(
    themeMode: AppThemeMode,
    incomingBookUri: Uri? = null,
    onIncomingBookUriConsumed: () -> Unit = {},
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val updater = remember(context) { GitHubUpdater(context.applicationContext) }
    val bookRepository = remember(context) { BookRepository(context.applicationContext) }
    val books by bookRepository.observeBooks().collectAsStateWithLifecycle(initialValue = emptyList())

    var updateState by remember { mutableStateOf(UpdateUiState()) }
    var isImporting by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TopLevelDestination.LIBRARY.route
    val showBottomBar = currentRoute == TopLevelDestination.LIBRARY.route ||
        currentRoute == TopLevelDestination.SETTINGS.route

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

    fun runUpdateCheck(manual: Boolean) {
        if (updateState.isChecking) return
        scope.launch {
            updateState = updateState.copy(isChecking = true, errorMessage = null)
            when (val result = updater.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    updateState = updateState.copy(
                        isChecking = false,
                        availableUpdate = result.info,
                        statusMessage = "Yeni sürüm bulundu: v${result.info.versionName}",
                        errorMessage = null,
                    )
                    if (manual) {
                        snackbarHostState.showSnackbar(
                            "Yeni sürüm bulundu: v${result.info.versionName}",
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    updateState = updateState.copy(
                        isChecking = false,
                        availableUpdate = null,
                        statusMessage = "Uygulama güncel.",
                        errorMessage = null,
                    )
                    if (manual) {
                        snackbarHostState.showSnackbar("Telkit zaten güncel.")
                    }
                }
                is UpdateCheckResult.Error -> {
                    updateState = updateState.copy(
                        isChecking = false,
                        errorMessage = if (manual) result.message else null,
                    )
                    if (manual) {
                        snackbarHostState.showSnackbar("Güncelleme denetlenemedi: ${result.message}")
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        runUpdateCheck(manual = false)
    }

    val hasUpdate = updateState.availableUpdate != null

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
                        val showBadge = destination == TopLevelDestination.SETTINGS && hasUpdate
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
                                if (showBadge) {
                                    BadgedBox(badge = { Badge() }) {
                                        Icon(
                                            imageVector = destination.icon,
                                            contentDescription = null,
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = null,
                                    )
                                }
                            },
                            label = { Text(text = destination.label) },
                            modifier = if (showBadge) {
                                Modifier.semantics {
                                    contentDescription = "Ayarlar, yeni güncelleme mevcut"
                                }
                            } else {
                                Modifier
                            },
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
                        onUpdateBookCover = { book, newTitle, newColorIndex ->
                            scope.launch {
                                bookRepository.updateCover(book.id, newTitle, newColorIndex)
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
                        updateState = updateState,
                        onThemeModeChange = onThemeModeChange,
                        onCheckUpdatesClick = { runUpdateCheck(manual = true) },
                        onDownloadClick = { info -> updater.openUpdateInBrowser(info) },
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
                        onBackClick = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

package com.tekindev.telkit.ui.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tekindev.telkit.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class PdfDocumentHolder(filePath: String) {
    private val file = File(filePath)
    private val mutex = Mutex()
    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null

    val pageCount: Int

    init {
        if (file.exists()) {
            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = pfd?.let { PdfRenderer(it) }
        }
        pageCount = renderer?.pageCount ?: 0
    }

    suspend fun renderPage(pageIndex: Int): Bitmap? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val pdfRenderer = renderer ?: return@withLock null
            if (pageIndex !in 0 until pdfRenderer.pageCount) return@withLock null
            runCatching {
                pdfRenderer.openPage(pageIndex).use { page ->
                    val scale = 2.0f
                    val width = (page.width * scale).toInt().coerceIn(720, 1800)
                    val height = (page.height * scale).toInt().coerceIn(960, 2600)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }.getOrNull()
        }
    }

    fun close() {
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
        renderer = null
        pfd = null
    }
}

@Composable
fun rememberPdfDocumentHolder(filePath: String): PdfDocumentHolder {
    val holder = remember(filePath) { PdfDocumentHolder(filePath) }
    DisposableEffect(holder) {
        onDispose { holder.close() }
    }
    return holder
}

@Composable
fun PdfOriginalPager(
    holder: PdfDocumentHolder,
    pagerState: PagerState,
    themeMode: AppThemeMode,
    zoomLevel: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorFilter = remember(themeMode) { pdfColorFilterFor(themeMode) }

    if (holder.pageCount <= 0) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "PDF sayfası görüntülenemedi.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
        }
        return
    }

    HorizontalPager(
        state = pagerState,
        userScrollEnabled = zoomLevel <= 1.05f,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) { pageIndex ->
        PdfPageView(
            holder = holder,
            pageIndex = pageIndex,
            colorFilter = colorFilter,
            externalZoom = zoomLevel,
            onZoomChange = onZoomChange,
        )
    }
}

@Composable
private fun PdfPageView(
    holder: PdfDocumentHolder,
    pageIndex: Int,
    colorFilter: ColorFilter?,
    externalZoom: Float,
    onZoomChange: (Float) -> Unit,
) {
    var bitmap by remember(holder, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var panOffset by remember(pageIndex) { mutableStateOf(Offset.Zero) }
    var localZoom by remember(pageIndex) { mutableFloatStateOf(externalZoom) }

    LaunchedEffect(externalZoom) {
        localZoom = externalZoom
        if (externalZoom <= 1.05f) panOffset = Offset.Zero
    }

    LaunchedEffect(holder, pageIndex) {
        bitmap = holder.renderPage(pageIndex)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pageIndex) {
                detectTapGestures(
                    onDoubleTap = {
                        val next = if (localZoom > 1.2f) 1f else 2.2f
                        localZoom = next
                        onZoomChange(next)
                        if (next == 1f) panOffset = Offset.Zero
                    },
                )
            }
            .pointerInput(pageIndex) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextZoom = (localZoom * zoom).coerceIn(1f, 3.5f)
                    localZoom = nextZoom
                    onZoomChange(nextZoom)
                    if (nextZoom > 1.05f) {
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-900f, 900f),
                            y = (panOffset.y + pan.y).coerceIn(-1200f, 1200f),
                        )
                    } else {
                        panOffset = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val currentBitmap = bitmap
        if (currentBitmap == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Sayfa ${pageIndex + 1} yükleniyor…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "PDF sayfa ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .graphicsLayer {
                        scaleX = localZoom
                        scaleY = localZoom
                        translationX = panOffset.x
                        translationY = panOffset.y
                    }
                    .semantics {
                        contentDescription = "PDF sayfa ${pageIndex + 1}"
                    },
            )
        }
    }
}

private fun pdfColorFilterFor(themeMode: AppThemeMode): ColorFilter? = when (themeMode) {
    AppThemeMode.LIGHT -> null
    AppThemeMode.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.96f, 0f, 0f, 0f, 0f,
                0f, 0.91f, 0f, 0f, 0f,
                0f, 0f, 0.80f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    AppThemeMode.DARK -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 232f,
                0f, -0.88f, 0f, 0f, 226f,
                0f, 0f, -0.88f, 0f, 218f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    AppThemeMode.HIGH_CONTRAST -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

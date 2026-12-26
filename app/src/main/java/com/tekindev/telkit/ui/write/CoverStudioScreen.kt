package com.tekindev.telkit.ui.write

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.tekindev.telkit.BuildConfig
import com.tekindev.telkit.data.repository.DraftRepository
import com.tekindev.telkit.domain.cover.BookCoverRenderer
import com.tekindev.telkit.domain.cover.CoverColorPresets
import com.tekindev.telkit.domain.cover.CoverDesignConfig
import com.tekindev.telkit.domain.cover.CoverEmblem
import com.tekindev.telkit.domain.cover.CoverFontStyle
import com.tekindev.telkit.domain.cover.CoverTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CoverStudioTab(val label: String) {
    TEMPLATE("Şablon"),
    COLOR("Renk"),
    TEXT("Metin"),
    EMBLEM("Rozet"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CoverStudioScreen(
    draftId: Long,
    repository: DraftRepository,
    onSaved: () -> Unit,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isLoading by remember(draftId) { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(CoverStudioTab.TEMPLATE) }

    var config by remember(draftId) {
        mutableStateOf(
            CoverDesignConfig(
                title = "Adsız Kitap",
                author = "Yazar",
            ),
        )
    }

    LaunchedEffect(draftId) {
        isLoading = true
        val book = repository.getDraftBookById(draftId)
        if (book != null) {
            config = CoverDesignConfig(
                title = book.title,
                subtitle = book.subtitle,
                author = book.author,
                genreTag = book.genre,
                paletteIndex = book.coverColorIndex.coerceIn(0, CoverColorPresets.lastIndex),
            )
        }
        isLoading = false
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val copiedPath = withContext(Dispatchers.IO) {
                BookCoverRenderer.copyPhotoToTemp(context, uri)
            }
            if (copiedPath != null) {
                config = config.copy(
                    backgroundPhotoPath = copiedPath,
                    template = CoverTemplate.PHOTO_SCRIM,
                )
            } else {
                Toast.makeText(context, "Fotoğraf okunamadı.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val previewBitmap by produceState<Bitmap?>(initialValue = null, config, isLoading) {
        if (isLoading) {
            value = null
            return@produceState
        }
        val rendered = withContext(Dispatchers.Default) {
            runCatching {
                BookCoverRenderer.renderBitmap(config, width = 480, height = 720)
            }.getOrNull()
        }
        value = rendered
    }

    fun saveCover() {
        if (isSaving) return
        scope.launch {
            isSaving = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val file = BookCoverRenderer.saveCoverPng(context, draftId, config)
                    repository.updateDraftCoverPath(draftId, file.absolutePath)
                    file
                }
            }
            isSaving = false
            result.onSuccess {
                Toast.makeText(context, "Kapak kaydedildi (1200×1800 PNG).", Toast.LENGTH_SHORT).show()
                onSaved()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Kapak kaydedilemedi.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun shareCoverPng() {
        scope.launch {
            val fileResult = withContext(Dispatchers.IO) {
                runCatching { BookCoverRenderer.prepareShareableCoverPng(context, config) }
            }
            fileResult.onSuccess { file ->
                val uri = FileProvider.getUriForFile(
                    context,
                    "${BuildConfig.APPLICATION_ID}.fileprovider",
                    file,
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, config.title)
                    clipData = ClipData.newRawUri("Telkit Kapak", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(shareIntent, "Kapağı PNG olarak paylaş"))
                }.onFailure {
                    Toast.makeText(context, "Paylaşım ekranı açılamadı.", Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                Toast.makeText(context, "Kapak oluşturulamadı.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kapak Stüdyosu",
                        maxLines = 1,
                        modifier = Modifier.semantics { heading() },
                    )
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
                        onClick = { shareCoverPng() },
                        enabled = !isLoading && !isSaving,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Kapağı PNG olarak paylaş" },
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                    }
                    TextButton(
                        onClick = { saveCover() },
                        enabled = !isLoading && !isSaving,
                    ) {
                        Text(
                            text = if (isSaving) "Kaydediliyor…" else "Kaydet",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { innerPadding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
            ) {
                // Live 2:3 preview stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.46f)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(vertical = 14.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .aspectRatio(2f / 3f),
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 4.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        val bmp = previewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Canlı kitap kapağı önizlemesi: ${config.title}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }

                // Controls sheet
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.54f),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val tabs = CoverStudioTab.entries
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            tabs.forEachIndexed { idx, tab ->
                                SegmentedButton(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                                    icon = {},
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            when (activeTab) {
                                CoverStudioTab.TEMPLATE -> {
                                    CoverTemplate.entries.forEach { template ->
                                        val selected = config.template == template
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable(role = Role.RadioButton) {
                                                    config = config.copy(template = template)
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainer
                                            },
                                            border = BorderStroke(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                },
                                            ),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = template.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                    Text(
                                                        text = template.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                CoverStudioTab.COLOR -> {
                                    Text(
                                        text = "Renk Paleti (12 yüksek kontrastlı seçenek)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        CoverColorPresets.forEachIndexed { idx, preset ->
                                            val selected = config.paletteIndex == idx && config.backgroundPhotoPath == null
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(preset.backgroundTop))
                                                    .border(
                                                        width = if (selected) 3.dp else 1.dp,
                                                        color = if (selected) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.outlineVariant
                                                        },
                                                        shape = CircleShape,
                                                    )
                                                    .clickable(role = Role.RadioButton) {
                                                        config = config.copy(
                                                            paletteIndex = idx,
                                                            backgroundPhotoPath = null,
                                                        )
                                                    }
                                                    .semantics { contentDescription = "${preset.name} paleti" },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(preset.surfaceAccent)),
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { photoPicker.launch(arrayOf("image/*")) },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Galeriden Fotoğraf")
                                        }
                                        if (config.backgroundPhotoPath != null) {
                                            OutlinedButton(
                                                onClick = { config = config.copy(backgroundPhotoPath = null) },
                                            ) {
                                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Kaldır")
                                            }
                                        }
                                    }

                                    if (config.backgroundPhotoPath != null) {
                                        Column {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = "Fotoğraf Karartma (Okunabilirlik)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                )
                                                Text(
                                                    text = "%${(config.scrimAlpha * 100).toInt()}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            Slider(
                                                value = config.scrimAlpha,
                                                onValueChange = { config = config.copy(scrimAlpha = it) },
                                                valueRange = CoverDesignConfig.MIN_SCRIM_ALPHA..CoverDesignConfig.MAX_SCRIM_ALPHA,
                                            )
                                        }
                                    }
                                }

                                CoverStudioTab.TEXT -> {
                                    OutlinedTextField(
                                        value = config.title,
                                        onValueChange = { config = config.copy(title = it) },
                                        label = { Text("Kitap Başlığı") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = config.subtitle,
                                        onValueChange = { config = config.copy(subtitle = it) },
                                        label = { Text("Alt Başlık (isteğe bağlı)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = config.author,
                                        onValueChange = { config = config.copy(author = it) },
                                        label = { Text("Yazar Adı") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OutlinedTextField(
                                        value = config.genreTag,
                                        onValueChange = { config = config.copy(genreTag = it) },
                                        label = { Text("Tür / Üst Etiket") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = "Yazı Tipi",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        CoverFontStyle.entries.forEach { font ->
                                            FilterChip(
                                                selected = config.fontStyle == font,
                                                onClick = { config = config.copy(fontStyle = font) },
                                                label = { Text(font.displayName) },
                                            )
                                        }
                                    }
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Başlık Boyutu",
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                            Text(
                                                text = "%.2f×".format(config.titleScale),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Slider(
                                            value = config.titleScale,
                                            onValueChange = { config = config.copy(titleScale = it) },
                                            valueRange = CoverDesignConfig.MIN_TITLE_SCALE..CoverDesignConfig.MAX_TITLE_SCALE,
                                        )
                                    }
                                }

                                CoverStudioTab.EMBLEM -> {
                                    Text(
                                        text = "Kapak Rozeti",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CoverEmblem.entries.forEach { emblem ->
                                            FilterChip(
                                                selected = config.emblem == emblem,
                                                onClick = { config = config.copy(emblem = emblem) },
                                                label = { Text(emblem.displayName) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

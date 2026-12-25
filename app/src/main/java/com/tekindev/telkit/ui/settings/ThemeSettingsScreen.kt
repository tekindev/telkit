package com.tekindev.telkit.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tekindev.telkit.ui.theme.AppThemeMode
import com.tekindev.telkit.ui.theme.colorSchemeFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsScreen(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Temalar ve Görünüm",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = "Ayarlara dön"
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = "Seçtiğin tema hem arayüze hem de tüm kitapların içine anında uygulanır.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 2×2 grid of 4 square preview tiles
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val modes = AppThemeMode.entries
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ThemePreviewTile(
                        mode = modes[0],
                        selected = modes[0] == themeMode,
                        onClick = { onThemeModeChange(modes[0]) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemePreviewTile(
                        mode = modes[1],
                        selected = modes[1] == themeMode,
                        onClick = { onThemeModeChange(modes[1]) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ThemePreviewTile(
                        mode = modes[2],
                        selected = modes[2] == themeMode,
                        onClick = { onThemeModeChange(modes[2]) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemePreviewTile(
                        mode = modes[3],
                        selected = modes[3] == themeMode,
                        onClick = { onThemeModeChange(modes[3]) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            LiveBookPreviewCard(themeMode = themeMode)
        }
    }
}

@Composable
private fun ThemePreviewTile(
    mode: AppThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewScheme = colorSchemeFor(mode)
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${mode.displayName} teması. ${mode.description}"
            },
        shape = RoundedCornerShape(18.dp),
        color = previewScheme.background,
        border = BorderStroke(if (selected) 2.5.dp else 1.dp, borderColor),
        shadowElevation = if (selected) 3.dp else 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = previewScheme.primaryContainer,
                ) {
                    Text(
                        text = "Aa",
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = previewScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }

                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = previewScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .border(1.5.dp, previewScheme.outline, CircleShape),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {},
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(previewScheme.onBackground.copy(alpha = 0.85f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(previewScheme.onBackground.copy(alpha = 0.35f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.82f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(previewScheme.primary.copy(alpha = 0.7f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(previewScheme.onBackground.copy(alpha = 0.35f)),
                )
            }

            Text(
                text = mode.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = previewScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LiveBookPreviewCard(themeMode: AppThemeMode) {
    val previewScheme = colorSchemeFor(themeMode)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = previewScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, previewScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoStories,
                    contentDescription = null,
                    tint = previewScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Canlı Okuma Önizlemesi — ${themeMode.displayName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = previewScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "Bölüm 1 — Başlangıç",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = previewScheme.onBackground,
            )
            Text(
                text = "Kitapların tüm satırları ve başlıkları seçtiğin tema rengiyle göz yormadan görüntülenir.",
                fontFamily = FontFamily.Serif,
                style = MaterialTheme.typography.bodyMedium,
                color = previewScheme.onBackground.copy(alpha = 0.9f),
            )
        }
    }
}

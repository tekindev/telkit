package com.tekindev.telkit.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File

data class CoverPalette(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val onCover: Color,
    val accent: Color,
)

val BookCoverPalettes = listOf(
    CoverPalette(
        name = "Kiremit",
        primary = Color(0xFF9E3B24),
        secondary = Color(0xFF6E2414),
        onCover = Color(0xFFFFF6EE),
        accent = Color(0xFFE7B874),
    ),
    CoverPalette(
        name = "Orman",
        primary = Color(0xFF27584B),
        secondary = Color(0xFF173830),
        onCover = Color(0xFFF1F8F5),
        accent = Color(0xFFC5DFB3),
    ),
    CoverPalette(
        name = "Gece",
        primary = Color(0xFF2D3E60),
        secondary = Color(0xFF1A253B),
        onCover = Color(0xFFF2F5FC),
        accent = Color(0xFF9EB9E8),
    ),
    CoverPalette(
        name = "Hardal",
        primary = Color(0xFF9B6A24),
        secondary = Color(0xFF6B4614),
        onCover = Color(0xFFFFF9F0),
        accent = Color(0xFFF4D59A),
    ),
    CoverPalette(
        name = "Bordo",
        primary = Color(0xFF6D2C3F),
        secondary = Color(0xFF471A27),
        onCover = Color(0xFFFDF3F6),
        accent = Color(0xFFE2B0BE),
    ),
    CoverPalette(
        name = "Taş",
        primary = Color(0xFF485159),
        secondary = Color(0xFF2E353B),
        onCover = Color(0xFFF4F6F8),
        accent = Color(0xFFBFC8D0),
    ),
)

@Composable
fun BookCoverCard(
    title: String,
    author: String,
    formatLabel: String,
    coverPath: String?,
    coverColorIndex: Int,
    modifier: Modifier = Modifier,
    showFormatBadge: Boolean = true,
) {
    val coverBitmap = remember(coverPath) {
        if (coverPath.isNullOrBlank()) {
            null
        } else {
            runCatching {
                val file = File(coverPath)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
            }.getOrNull()
        }
    }

    val palette = BookCoverPalettes.getOrElse(coverColorIndex) { BookCoverPalettes.first() }
    val shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 14.dp, bottomEnd = 14.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clearAndSetSemantics {},
        shape = shape,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        if (coverBitmap != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                Image(
                    bitmap = coverBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (showFormatBadge) {
                    FormatBadge(
                        label = formatLabel,
                        containerColor = Color.Black.copy(alpha = 0.62f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                    )
                }
            }
        } else {
            // Editorial typographic cover
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.primary, palette.secondary),
                        ),
                    ),
            ) {
                // Spine shadow bar
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(10.dp)
                        .background(Color.Black.copy(alpha = 0.22f)),
                )

                // Decorative inset frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)
                        .border(
                            width = 1.dp,
                            color = palette.accent.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(6.dp),
                        )
                        .padding(10.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (showFormatBadge) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                FormatBadge(
                                    label = formatLabel,
                                    containerColor = palette.onCover.copy(alpha = 0.16f),
                                    contentColor = palette.onCover,
                                )
                            }
                        } else {
                            Box(modifier = Modifier.height(2.dp))
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(palette.accent),
                            )
                            Text(
                                text = title,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.onCover,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(palette.accent),
                            )
                        }

                        Text(
                            text = author,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.onCover.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatBadge(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

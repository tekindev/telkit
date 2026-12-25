package com.tekindev.telkit.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tekindev.telkit.data.preferences.ReaderFontFamily
import com.tekindev.telkit.data.preferences.ReaderFontWeight
import com.tekindev.telkit.data.preferences.ReaderPreferences
import com.tekindev.telkit.data.preferences.ReaderSettings
import com.tekindev.telkit.data.preferences.ReaderTextAlign
import com.tekindev.telkit.data.preferences.ReadingMode
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TypographySettingsScreen(
    settings: ReaderSettings,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onParagraphSpacingChange: (Int) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onFontFamilyChange: (ReaderFontFamily) -> Unit,
    onFontWeightChange: (ReaderFontWeight) -> Unit,
    onTextAlignChange: (ReaderTextAlign) -> Unit,
    onFirstLineIndentChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onReadingModeChange: (ReadingMode) -> Unit,
    onResetClick: () -> Unit,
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
                        text = "Yazı Ayarları",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "Ayarlara dön" },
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
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LiveTypographyPreview(settings = settings)

            // Size & Spacing Card
            ControlCard(title = "Boyut ve Boşluklar") {
                SliderWithSteppers(
                    label = "Yazı Boyutu",
                    valueLabel = "${settings.fontSizeSp.roundToInt()} pt",
                    value = settings.fontSizeSp,
                    valueRange = ReaderPreferences.MIN_FONT_SIZE..ReaderPreferences.MAX_FONT_SIZE,
                    onValueChange = onFontSizeChange,
                    onDecrement = { onFontSizeChange(settings.fontSizeSp - 1f) },
                    onIncrement = { onFontSizeChange(settings.fontSizeSp + 1f) },
                    decrementLabel = "Yazı boyutunu küçült",
                    incrementLabel = "Yazı boyutunu büyüt",
                )

                SliderWithSteppers(
                    label = "Satır Aralığı",
                    valueLabel = "%.1f×".format(settings.lineHeightMultiplier),
                    value = settings.lineHeightMultiplier,
                    valueRange = ReaderPreferences.MIN_LINE_HEIGHT..ReaderPreferences.MAX_LINE_HEIGHT,
                    onValueChange = onLineHeightChange,
                    onDecrement = { onLineHeightChange(settings.lineHeightMultiplier - 0.1f) },
                    onIncrement = { onLineHeightChange(settings.lineHeightMultiplier + 0.1f) },
                    decrementLabel = "Satır aralığını azalt",
                    incrementLabel = "Satır aralığını artır",
                )

                SliderControl(
                    label = "Paragraf Boşluğu",
                    valueLabel = "${settings.paragraphSpacingDp} dp",
                    value = settings.paragraphSpacingDp.toFloat(),
                    valueRange = ReaderPreferences.MIN_PARAGRAPH_SPACING.toFloat()..
                        ReaderPreferences.MAX_PARAGRAPH_SPACING.toFloat(),
                    onValueChange = { onParagraphSpacingChange(it.roundToInt()) },
                )

                SliderControl(
                    label = "Harf Aralığı",
                    valueLabel = "%+.1f sp".format(settings.letterSpacingSp),
                    value = settings.letterSpacingSp,
                    valueRange = ReaderPreferences.MIN_LETTER_SPACING..ReaderPreferences.MAX_LETTER_SPACING,
                    onValueChange = onLetterSpacingChange,
                )

                SliderControl(
                    label = "Kenar Boşluğu",
                    valueLabel = "${settings.horizontalMarginDp} dp",
                    value = settings.horizontalMarginDp.toFloat(),
                    valueRange = ReaderPreferences.MIN_MARGIN_DP.toFloat()..
                        ReaderPreferences.MAX_MARGIN_DP.toFloat(),
                    onValueChange = { onMarginChange(it.roundToInt()) },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(12 to "Dar", 22 to "Orta", 34 to "Geniş").forEach { (dp, label) ->
                        FilterChip(
                            selected = abs(settings.horizontalMarginDp - dp) <= 4,
                            onClick = { onMarginChange(dp) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // Font Style Card
            ControlCard(title = "Yazı Tipi ve Stil") {
                Text(
                    text = "Yazı Tipi",
                    style = MaterialTheme.typography.titleMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReaderFontFamily.entries.forEach { family ->
                        FilterChip(
                            selected = family == settings.fontFamily,
                            onClick = { onFontFamilyChange(family) },
                            label = { Text(family.displayName) },
                        )
                    }
                }

                Text(
                    text = "Yazı Kalınlığı",
                    style = MaterialTheme.typography.titleMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReaderFontWeight.entries.forEach { weight ->
                        FilterChip(
                            selected = weight == settings.fontWeight,
                            onClick = { onFontWeightChange(weight) },
                            label = { Text(weight.displayName) },
                        )
                    }
                }
            }

            // Layout & Alignment Card
            ControlCard(title = "Düzen ve Hizalama") {
                Text(
                    text = "Metin Hizalama",
                    style = MaterialTheme.typography.titleMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReaderTextAlign.entries.forEach { align ->
                        FilterChip(
                            selected = align == settings.textAlign,
                            onClick = { onTextAlignChange(align) },
                            label = { Text(align.displayName) },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Paragraf İlk Satır Girintisi",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Her paragrafın ilk satırını içeriden başlatır.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.firstLineIndent,
                        onCheckedChange = onFirstLineIndentChange,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Okurken Ekranı Açık Tut",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Kitap açıkken ekranın kendiliğinden kapanmasını engeller.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = settings.keepScreenOn,
                        onCheckedChange = onKeepScreenOnChange,
                    )
                }

                Text(
                    text = "Okuma Modu",
                    style = MaterialTheme.typography.titleMedium,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReadingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == settings.readingMode,
                            onClick = { onReadingModeChange(mode) },
                            label = { Text(mode.displayName) },
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onResetClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Varsayılan Yazı Ayarlarına Sıfırla",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun LiveTypographyPreview(settings: ReaderSettings) {
    val paragraphStyle = TextStyle(
        fontFamily = settings.fontFamily.composeFont,
        fontWeight = settings.fontWeight.composeWeight,
        fontSize = settings.fontSizeSp.sp,
        lineHeight = (settings.fontSizeSp * settings.lineHeightMultiplier).sp,
        letterSpacing = settings.letterSpacingSp.sp,
        textAlign = settings.textAlign.composeAlign,
        textIndent = if (settings.firstLineIndent) {
            TextIndent(firstLine = (settings.fontSizeSp * 1.4f).sp)
        } else {
            TextIndent.None
        },
        color = MaterialTheme.colorScheme.onSurface,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = settings.horizontalMarginDp.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(settings.paragraphSpacingDp.dp),
        ) {
            Text(
                text = "Canlı Önizleme",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Bölüm 1 — Yeni Sayfa",
                fontFamily = settings.fontFamily.composeFont,
                fontWeight = FontWeight.Bold,
                fontSize = (settings.fontSizeSp + 5f).sp,
                lineHeight = (settings.fontSizeSp + 5f).sp * 1.25f,
                letterSpacing = settings.letterSpacingSp.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Sabahın erken saatlerinde pencereden süzülen yumuşak ışık, masadaki açık kitabın satırlarını aydınlatıyordu.",
                style = paragraphStyle,
            )
            Text(
                text = "Satır aralığı, harf boşluğu ve yazı tipi değişikliklerini burada anlık olarak görebilirsin.",
                style = paragraphStyle,
            )
        }
    }
}

@Composable
private fun ControlCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun SliderWithSteppers(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decrementLabel: String,
    incrementLabel: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onDecrement,
                enabled = value > valueRange.start + 0.01f,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = decrementLabel },
            ) {
                Icon(imageVector = Icons.Rounded.Remove, contentDescription = null)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onIncrement,
                enabled = value < valueRange.endInclusive - 0.01f,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = incrementLabel },
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
            }
        }
    }
}

@Composable
private fun SliderControl(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

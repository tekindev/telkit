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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tekindev.telkit.data.preferences.SleepTimerOption
import com.tekindev.telkit.data.preferences.TtsPreferences
import com.tekindev.telkit.data.preferences.TtsSettings
import com.tekindev.telkit.data.tts.TelkitTtsController
import com.tekindev.telkit.data.tts.TtsVoiceInfo
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TtsSettingsScreen(
    settings: TtsSettings,
    onPitchChange: (Int) -> Unit,
    onRateChange: (Float) -> Unit,
    onVoiceChange: (String?) -> Unit,
    onDefaultTimerChange: (SleepTimerOption) -> Unit,
    onResetClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isReady by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var voices by remember { mutableStateOf<List<TtsVoiceInfo>>(emptyList()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val ttsController = remember(context) {
        TelkitTtsController(
            context = context,
            onReadyChanged = { ready -> isReady = ready },
            onVoicesLoaded = { list -> voices = list },
            onBlockFinished = { isTesting = false },
            onError = { err ->
                isTesting = false
                errorMessage = err
            },
        )
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.shutdown() }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Metin Okuma",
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
            // Pitch & Speed card
            TtsSectionCard(title = "Ses Perdesi ve Hız") {
                Text(
                    text = "Cihazın dahili çevrimdışı ses motoru kullanılır; internet bağlantısı gerekmez.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Pitch
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "Ses Perdesi", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "%${settings.pitchPercent}",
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
                            onClick = { onPitchChange(settings.pitchPercent - 5) },
                            enabled = settings.pitchPercent > 0,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Ses perdesini düşür" },
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null)
                        }
                        Slider(
                            value = settings.pitchPercent.toFloat(),
                            onValueChange = { onPitchChange(it.roundToInt()) },
                            valueRange = 0f..100f,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onPitchChange(settings.pitchPercent + 5) },
                            enabled = settings.pitchPercent < 100,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Ses perdesini yükselt" },
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                        }
                    }
                }

                // Speech Rate
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "Konuşma Hızı", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "%.1f×".format(settings.speechRate),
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
                            onClick = { onRateChange(settings.speechRate - 0.1f) },
                            enabled = settings.speechRate > TtsPreferences.MIN_SPEECH_RATE + 0.01f,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Konuşma hızını azalt" },
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null)
                        }
                        Slider(
                            value = settings.speechRate,
                            onValueChange = { onRateChange(it) },
                            valueRange = TtsPreferences.MIN_SPEECH_RATE..TtsPreferences.MAX_SPEECH_RATE,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onRateChange(settings.speechRate + 0.1f) },
                            enabled = settings.speechRate < TtsPreferences.MAX_SPEECH_RATE - 0.01f,
                            modifier = Modifier
                                .size(48.dp)
                                .semantics { contentDescription = "Konuşma hızını artır" },
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = {
                        errorMessage = null
                        if (isTesting) {
                            ttsController.stop()
                            isTesting = false
                        } else {
                            val ok = ttsController.speakSample(settings)
                            isTesting = ok
                            if (!ok) errorMessage = "Ses örneği oynatılamadı."
                        }
                    },
                    enabled = isReady,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = if (isTesting) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isTesting) "Durdur" else "Sesi Test Et",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Sleep Timer default card
            TtsSectionCard(title = "Varsayılan Uyku Zamanlayıcısı") {
                val options = SleepTimerOption.entries
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = option == settings.defaultSleepTimer,
                            onClick = { onDefaultTimerChange(option) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                            icon = {},
                            label = {
                                Text(
                                    text = option.displayName,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                    }
                }
            }

            // Voice selector card
            TtsSectionCard(title = "Ses Tonu") {
                Column(modifier = Modifier.selectableGroup()) {
                    VoiceOptionRow(
                        label = "Sistem Varsayılanı",
                        selected = settings.voiceName == null,
                        onClick = { onVoiceChange(null) },
                    )
                    voices.forEach { voice ->
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                        VoiceOptionRow(
                            label = voice.label,
                            selected = settings.voiceName == voice.name,
                            onClick = { onVoiceChange(voice.name) },
                        )
                    }
                    if (voices.isEmpty() && isReady) {
                        Text(
                            text = "Ek çevrimdışı ses paketi bulunamadı; sistem varsayılan sesi kullanılacak.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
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
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Varsayılanlara Sıfırla (Perde %19, Hız 1.0×)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun TtsSectionCard(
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
private fun VoiceOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

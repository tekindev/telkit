package com.tekindev.telkit.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tekindev.telkit.BuildConfig
import com.tekindev.telkit.data.logging.AppErrorLogger
import com.tekindev.telkit.data.preferences.ReaderSettings
import com.tekindev.telkit.data.preferences.TtsSettings
import com.tekindev.telkit.domain.stats.ReadingStatsSummary
import com.tekindev.telkit.ui.theme.AppThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: AppThemeMode,
    readerSettings: ReaderSettings,
    ttsSettings: TtsSettings,
    statsSummary: ReadingStatsSummary,
    errorLogSizeLabel: String,
    errorLogPreviewText: String?,
    onOpenThemesClick: () -> Unit,
    onOpenTypographyClick: () -> Unit,
    onOpenTtsClick: () -> Unit,
    onOpenStatsClick: () -> Unit,
    onOpenGitHubReleasesClick: () -> Unit,
    onOpenBackupClick: () -> Unit,
    onOpenErrorLogPreviewClick: () -> Unit,
    onDismissErrorLogPreview: () -> Unit,
    onConfirmSendErrorLogClick: () -> Unit,
    onClearErrorLogClick: () -> Unit,
    onOpenGitHubRepoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showAboutDialog by remember { mutableStateOf(false) }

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
                        text = "Ayarlar",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsMenuCard(
                icon = Icons.Rounded.Palette,
                title = "Temalar ve Görünüm",
                subtitle = "Seçili tema: ${themeMode.displayName}",
                accessibilityLabel = "Temalar ve Görünüm. Şu anki tema ${themeMode.displayName}. Açmak için dokun.",
                onClick = onOpenThemesClick,
            )

            val typographySummary = "${readerSettings.fontSizeSp.roundToInt()} pt • ${readerSettings.fontFamily.displayName} • ${"%.1f".format(readerSettings.lineHeightMultiplier)}× satır"
            SettingsMenuCard(
                icon = Icons.Rounded.TextFields,
                title = "Yazı Ayarları",
                subtitle = typographySummary,
                accessibilityLabel = "Yazı Ayarları. $typographySummary. Açmak için dokun.",
                onClick = onOpenTypographyClick,
            )

            val ttsSummary = "Perde %${ttsSettings.pitchPercent} • Hız ${"%.1f".format(ttsSettings.speechRate)}×"
            SettingsMenuCard(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = "Metin Okuma",
                subtitle = ttsSummary,
                accessibilityLabel = "Metin Okuma ayarları. $ttsSummary. Açmak için dokun.",
                onClick = onOpenTtsClick,
            )

            val statsSummaryText = "Bugün ${statsSummary.todayMinutes} dk • ${statsSummary.finishedBooks}/${statsSummary.totalBooks} kitap bitti"
            SettingsMenuCard(
                icon = Icons.Rounded.BarChart,
                title = "İstatistiklerim",
                subtitle = statsSummaryText,
                accessibilityLabel = "Okuma istatistiklerim. $statsSummaryText. Açmak için dokun.",
                onClick = onOpenStatsClick,
            )

            SettingsMenuCard(
                icon = Icons.Rounded.SystemUpdate,
                title = "Güncellemeler (GitHub)",
                subtitle = "Yüklü sürüm: v${BuildConfig.VERSION_NAME} • Yeni sürümleri tarayıcıda aç",
                accessibilityLabel = "GitHub üzerinde güncellemeleri kontrol et. Yüklü sürüm ${BuildConfig.VERSION_NAME}.",
                trailingIcon = Icons.Rounded.OpenInBrowser,
                onClick = onOpenGitHubReleasesClick,
            )

            SettingsMenuCard(
                icon = Icons.Rounded.Backup,
                title = "Yedekleme ve Geri Yükleme",
                subtitle = "Google Drive / Cihaz • Taslaklar, kapaklar ve notlar",
                accessibilityLabel = "Yedekleme ve geri yükleme. Google Drive veya cihaza tam yedek oluştur ya da yedekten geri yükle.",
                onClick = onOpenBackupClick,
            )

            SettingsMenuCard(
                icon = Icons.Rounded.BugReport,
                title = "Hata Günlüğü Gönder",
                subtitle = "$errorLogSizeLabel / 1 MB • Belge içeriği içermez",
                accessibilityLabel = "Hata günlüğü gönder. ${AppErrorLogger.SUPPORT_EMAIL} adresine e-posta ile teknik kayıt gönder. Ön izlemeyi açmak için dokun. Boyut $errorLogSizeLabel. Belge içeriği içermez.",
                trailingIcon = Icons.Rounded.Email,
                onClick = onOpenErrorLogPreviewClick,
            )

            SettingsMenuCard(
                icon = Icons.Rounded.Code,
                title = "Hakkında",
                subtitle = "Açık kaynaklı, çevrimdışı kitap okuyucu",
                accessibilityLabel = "Telkit hakkında bilgi al",
                onClick = { showAboutDialog = true },
            )
        }
    }

    if (errorLogPreviewText != null) {
        AlertDialog(
            onDismissRequest = onDismissErrorLogPreview,
            title = { Text("Hata Günlüğü Ön İzleme") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Alıcı: ${AppErrorLogger.SUPPORT_EMAIL}\nGönderilecek dosya tam olarak aşağıdadır. Hiçbir kitap veya belge içeriği içermez.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 100.dp, max = 300.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                        ) {
                            Text(
                                text = errorLogPreviewText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onConfirmSendErrorLogClick) {
                    Text("E-posta ile Gönder")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onClearErrorLogClick) {
                        Text("Temizle")
                    }
                    TextButton(onClick = onDismissErrorLogPreview) {
                        Text("Kapat")
                    }
                }
            },
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Telkit Hakkında") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Telkit, kitaplarını ve belgelerini reklamsız, internetsiz ve göz yormadan okuyup dinleyebilmen için geliştirilmiş açık kaynaklı bir Android kitap okuyucusudur.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "• Desteklenen formatlar: EPUB, PDF, DOCX ve TXT",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "• Gizlilik: İnternet ve depolama izni istemez; kitapların ve notların yalnızca cihazında saklanır, hiçbir veri toplanmaz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "• Erişilebilirlik: TalkBack ekran okuyucu, çevrimdışı sesli okuma (TTS), yüksek kontrastlı temalar ve özelleştirilebilir yazı ayarlarıyla herkes için rahat okuma sunar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        InfoRow(label = "Uygulama", value = "Telkit")
                        InfoRow(label = "Sürüm", value = "v${BuildConfig.VERSION_NAME}")
                        InfoRow(label = "Geliştirici", value = "tekindev")
                        InfoRow(label = "Lisans", value = "MIT (Açık Kaynak)")
                        InfoRow(label = "İletişim", value = AppErrorLogger.SUPPORT_EMAIL)
                        InfoRow(label = "Kaynak Kod", value = "github.com/tekindev/telkit")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAboutDialog = false
                        onOpenGitHubRepoClick()
                    },
                ) {
                    Text("GitHub'da Aç")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Kapat")
                }
            },
        )
    }
}

@Composable
private fun SettingsMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accessibilityLabel: String,
    onClick: () -> Unit,
    trailingIcon: ImageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
            },
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
        )
    }
}

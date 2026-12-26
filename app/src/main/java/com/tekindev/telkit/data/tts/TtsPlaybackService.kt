package com.tekindev.telkit.data.tts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.tekindev.telkit.MainActivity
import com.tekindev.telkit.R
import com.tekindev.telkit.data.logging.AppErrorLogger
import com.tekindev.telkit.data.preferences.SleepTimerOption
import com.tekindev.telkit.data.preferences.TtsSettings
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TtsPlaybackState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val bookId: Long = -1L,
    val bookTitle: String = "",
    val chapterTitle: String = "",
    val chapterIndex: Int = 0,
    val blockIndex: Int = 0,
    val timerOption: SleepTimerOption = SleepTimerOption.OFF,
    val remainingTimerSeconds: Int = 0,
    val errorMessage: String? = null,
)

object TtsPlaybackHub {
    internal data class StartRequest(
        val bookId: Long,
        val bookTitle: String,
        val book: ParsedBook,
        val startChapter: Int,
        val startBlock: Int,
        val settings: TtsSettings,
        val timerOption: SleepTimerOption,
    )

    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    @Volatile
    internal var pendingRequest: StartRequest? = null

    internal fun updateState(newState: TtsPlaybackState) {
        _state.value = newState
    }

    fun start(
        context: Context,
        bookId: Long,
        bookTitle: String,
        book: ParsedBook,
        startChapter: Int,
        startBlock: Int,
        settings: TtsSettings,
    ) {
        val timer = settings.defaultSleepTimer
        pendingRequest = StartRequest(
            bookId = bookId,
            bookTitle = bookTitle,
            book = book,
            startChapter = startChapter,
            startBlock = startBlock,
            settings = settings,
            timerOption = timer,
        )
        val intent = Intent(context, TtsPlaybackService::class.java).apply {
            action = TtsPlaybackService.ACTION_START
        }
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }.onFailure { err ->
            AppErrorLogger.error("TTS_SVC", "Ön plan servisi başlatılamadı", throwable = err)
            updateState(
                TtsPlaybackState(
                    errorMessage = "Sesli okuma başlatılamadı. Cihazın Metin Okuma (TTS) motorunu kontrol edin.",
                ),
            )
        }
    }

    fun togglePause(context: Context) {
        val intent = Intent(context, TtsPlaybackService::class.java).apply {
            action = TtsPlaybackService.ACTION_TOGGLE_PAUSE
        }
        runCatching { context.startService(intent) }
            .onFailure { err ->
                AppErrorLogger.error("TTS_SVC", "Duraklatma/devam komutu başarısız", throwable = err)
            }
    }

    fun cycleSleepTimer(context: Context) {
        val intent = Intent(context, TtsPlaybackService::class.java).apply {
            action = TtsPlaybackService.ACTION_CYCLE_TIMER
        }
        runCatching { context.startService(intent) }
            .onFailure { err ->
                AppErrorLogger.error("TTS_SVC", "Uyku zamanlayıcısı komutu başarısız", throwable = err)
            }
    }

    fun stop(context: Context) {
        val intent = Intent(context, TtsPlaybackService::class.java).apply {
            action = TtsPlaybackService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
            .onFailure { err ->
                AppErrorLogger.error("TTS_SVC", "Durdurma komutu başarısız", throwable = err)
            }
    }
}

class TtsPlaybackService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ttsController: TelkitTtsController? = null
    private var isEngineReady: Boolean = false
    private var pendingSpeakAfterReady: Boolean = false
    private var timerJob: Job? = null

    private var activeBook: ParsedBook? = null
    private var activeSettings: TtsSettings = TtsSettings()
    private var currentChunkIndex: Int = 0
    private var currentChunks: List<String> = emptyList()

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                val state = TtsPlaybackHub.state.value
                if (state.isActive && !state.isPaused) {
                    AppErrorLogger.info("TTS_SVC", "Ses odağı kaybedildi, duraklatılıyor")
                    pausePlayback()
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        createNotificationChannel()
        ttsController = TelkitTtsController(
            context = applicationContext,
            onReadyChanged = { ready ->
                isEngineReady = ready
                if (ready && pendingSpeakAfterReady) {
                    pendingSpeakAfterReady = false
                    val s = TtsPlaybackHub.state.value
                    speakCurrent(s.chapterIndex, s.blockIndex, chunkIndex = 0)
                }
            },
            onBlockFinished = { utteranceId ->
                handleUtteranceFinished(utteranceId)
            },
            onError = { err ->
                AppErrorLogger.error("TTS_SVC", "TTS hatası: $err")
                stopPlayback(preserveError = err)
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart()
            ACTION_TOGGLE_PAUSE -> handleTogglePause()
            ACTION_CYCLE_TIMER -> handleCycleTimer()
            ACTION_STOP -> {
                AppErrorLogger.info("TTS_SVC", "Kullanıcı tarafından durduruldu")
                stopPlayback()
            }
        }
        return START_NOT_STICKY
    }

    private fun handleStart() {
        val req = TtsPlaybackHub.pendingRequest ?: run {
            AppErrorLogger.warn("TTS_SVC", "Bekleyen başlatma isteği yok")
            stopPlayback()
            return
        }
        activeBook = req.book
        activeSettings = req.settings
        currentChunkIndex = 0
        currentChunks = emptyList()

        val chTitle = req.book.chapters.getOrNull(req.startChapter)?.title ?: req.bookTitle
        val initialTimerSec = req.timerOption.minutes * 60

        AppErrorLogger.info(
            "TTS_SVC",
            "Başlatıldı (bölüm=${req.startChapter}, blok=${req.startBlock}, toplamBölüm=${req.book.chapters.size})",
        )

        TtsPlaybackHub.updateState(
            TtsPlaybackState(
                isActive = true,
                isPaused = false,
                bookId = req.bookId,
                bookTitle = req.bookTitle,
                chapterTitle = chTitle,
                chapterIndex = req.startChapter,
                blockIndex = req.startBlock,
                timerOption = req.timerOption,
                remainingTimerSeconds = initialTimerSec,
                errorMessage = null,
            ),
        )

        startForegroundCompat(buildNotification(TtsPlaybackHub.state.value))
        restartTimerLoopIfNeeded()

        if (isEngineReady) {
            speakCurrent(req.startChapter, req.startBlock, chunkIndex = 0)
        } else {
            pendingSpeakAfterReady = true
        }
    }

    private fun handleTogglePause() {
        val state = TtsPlaybackHub.state.value
        if (!state.isActive) return
        if (state.isPaused) {
            AppErrorLogger.info("TTS_SVC", "Devam ediliyor (bölüm=${state.chapterIndex}, blok=${state.blockIndex})")
            TtsPlaybackHub.updateState(state.copy(isPaused = false, errorMessage = null))
            speakCurrent(state.chapterIndex, state.blockIndex, chunkIndex = currentChunkIndex)
            updateNotification(TtsPlaybackHub.state.value)
            restartTimerLoopIfNeeded()
        } else {
            AppErrorLogger.info("TTS_SVC", "Duraklatıldı (bölüm=${state.chapterIndex}, blok=${state.blockIndex})")
            pausePlayback()
        }
    }

    private fun pausePlayback() {
        val state = TtsPlaybackHub.state.value
        if (!state.isActive) return
        TtsPlaybackHub.updateState(state.copy(isPaused = true))
        ttsController?.stop()
        abandonAudioFocus()
        updateNotification(TtsPlaybackHub.state.value)
        restartTimerLoopIfNeeded()
    }

    private fun handleCycleTimer() {
        val state = TtsPlaybackHub.state.value
        if (!state.isActive) return
        val nextTimer = state.timerOption.next()
        TtsPlaybackHub.updateState(
            state.copy(
                timerOption = nextTimer,
                remainingTimerSeconds = nextTimer.minutes * 60,
            ),
        )
        updateNotification(TtsPlaybackHub.state.value)
        restartTimerLoopIfNeeded()
    }

    private fun handleUtteranceFinished(utteranceId: String) {
        val state = TtsPlaybackHub.state.value
        if (!state.isActive || state.isPaused || !utteranceId.startsWith("svc_")) {
            return
        }
        val book = activeBook ?: return
        val parts = utteranceId.removePrefix("svc_").split("_")
        val chIdx = parts.getOrNull(0)?.toIntOrNull() ?: return
        val blkIdx = parts.getOrNull(1)?.toIntOrNull() ?: return
        val chunkIdx = parts.getOrNull(2)?.toIntOrNull() ?: 0
        val chunkTotal = parts.getOrNull(3)?.toIntOrNull() ?: 1

        if (chunkIdx + 1 < chunkTotal) {
            speakCurrent(chIdx, blkIdx, chunkIndex = chunkIdx + 1)
            return
        }

        val chapter = book.chapters.getOrNull(chIdx)
        when {
            chapter != null && blkIdx + 1 < chapter.blocks.size -> speakCurrent(chIdx, blkIdx + 1, chunkIndex = 0)
            chIdx + 1 < book.chapters.size -> speakCurrent(chIdx + 1, 0, chunkIndex = 0)
            else -> {
                AppErrorLogger.info("TTS_SVC", "Kitap sonuna ulaşıldı, durduruluyor")
                stopPlayback()
            }
        }
    }

    private fun speakCurrent(chapterIndex: Int, blockIndex: Int, chunkIndex: Int) {
        val book = activeBook ?: return
        val chapter = book.chapters.getOrNull(chapterIndex) ?: run {
            stopPlayback()
            return
        }
        val block = chapter.blocks.getOrNull(blockIndex)
        val text = when (block) {
            is ContentBlock.Heading -> block.text
            is ContentBlock.Paragraph -> block.text
            is ContentBlock.Quote -> block.text
            null -> ""
        }
        if (text.isBlank()) {
            if (blockIndex + 1 < chapter.blocks.size) {
                speakCurrent(chapterIndex, blockIndex + 1, chunkIndex = 0)
            } else if (chapterIndex + 1 < book.chapters.size) {
                speakCurrent(chapterIndex + 1, 0, chunkIndex = 0)
            } else {
                stopPlayback()
            }
            return
        }

        val chunks = if (chunkIndex > 0 && currentChunks.isNotEmpty() &&
            TtsPlaybackHub.state.value.chapterIndex == chapterIndex &&
            TtsPlaybackHub.state.value.blockIndex == blockIndex
        ) {
            currentChunks
        } else {
            splitTextForTts(text)
        }
        if (chunks.isEmpty()) {
            speakCurrent(chapterIndex, blockIndex + 1, chunkIndex = 0)
            return
        }
        val safeChunkIndex = chunkIndex.coerceIn(0, chunks.lastIndex)
        currentChunks = chunks
        currentChunkIndex = safeChunkIndex

        requestAudioFocus()

        val nextState = TtsPlaybackHub.state.value.copy(
            chapterIndex = chapterIndex,
            blockIndex = blockIndex,
            chapterTitle = chapter.title,
        )
        TtsPlaybackHub.updateState(nextState)
        updateNotification(nextState)

        val started = ttsController?.speak(
            text = chunks[safeChunkIndex],
            settings = activeSettings,
            utteranceId = "svc_${chapterIndex}_${blockIndex}_${safeChunkIndex}_${chunks.size}",
        ) == true

        if (!started) {
            AppErrorLogger.error(
                "TTS_SVC",
                "speak() false döndü (bölüm=$chapterIndex, blok=$blockIndex, parça=$safeChunkIndex/${chunks.size})",
            )
            stopPlayback(
                preserveError = "Sesli okuma başlatılamadı. Cihazın Metin Okuma (TTS) motorunu kontrol edin.",
            )
        }
    }

    private fun requestAudioFocus() {
        val manager = audioManager ?: return
        if (hasAudioFocus) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(audioFocusChangeListener)
            .setWillPauseWhenDucked(false)
            .build()
        audioFocusRequest = request
        val result = runCatching { manager.requestAudioFocus(request) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!hasAudioFocus) {
            AppErrorLogger.warn("TTS_SVC", "Ses odağı alınamadı (kod=$result)")
        }
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        val request = audioFocusRequest ?: return
        runCatching { manager.abandonAudioFocusRequest(request) }
        hasAudioFocus = false
    }

    private fun restartTimerLoopIfNeeded() {
        timerJob?.cancel()
        val state = TtsPlaybackHub.state.value
        if (!state.isActive || state.isPaused || state.timerOption == SleepTimerOption.OFF) {
            return
        }
        timerJob = serviceScope.launch {
            while (true) {
                delay(1_000L)
                val current = TtsPlaybackHub.state.value
                if (!current.isActive || current.isPaused || current.timerOption == SleepTimerOption.OFF) {
                    break
                }
                val remaining = (current.remainingTimerSeconds - 1).coerceAtLeast(0)
                TtsPlaybackHub.updateState(current.copy(remainingTimerSeconds = remaining))
                if (remaining == 0) {
                    AppErrorLogger.info("TTS_SVC", "Uyku zamanlayıcısı doldu, durduruluyor")
                    stopPlayback()
                    break
                }
                if (remaining % 15 == 0) {
                    updateNotification(TtsPlaybackHub.state.value)
                }
            }
        }
    }

    private fun stopPlayback(preserveError: String? = null) {
        timerJob?.cancel()
        pendingSpeakAfterReady = false
        currentChunks = emptyList()
        currentChunkIndex = 0
        ttsController?.stop()
        abandonAudioFocus()
        TtsPlaybackHub.updateState(TtsPlaybackState(errorMessage = preserveError))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(state: TtsPlaybackState) {
        if (!state.isActive) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(state))
    }

    private fun buildNotification(state: TtsPlaybackState): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleIntent = Intent(this, TtsPlaybackService::class.java).apply {
            action = ACTION_TOGGLE_PAUSE
        }
        val togglePending = PendingIntent.getService(
            this,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, TtsPlaybackService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val statusPrefix = if (state.isPaused) "Duraklatıldı" else "Okunuyor"
        val timerSuffix = if (state.timerOption != SleepTimerOption.OFF) {
            val m = state.remainingTimerSeconds / 60
            val s = state.remainingTimerSeconds % 60
            " • %02d:%02d".format(m, s)
        } else {
            ""
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(state.bookTitle.ifBlank { "Telkit" })
            .setContentText("$statusPrefix • ${state.chapterTitle}$timerSuffix")
            .setContentIntent(contentPending)
            .setOngoing(!state.isPaused)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                if (state.isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (state.isPaused) "Devam Et" else "Duraklat",
                togglePending,
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Durdur",
                stopPending,
            )
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Sesli Okuma",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Arka planda kitap seslendirme kontrolleri"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        timerJob?.cancel()
        serviceScope.cancel()
        abandonAudioFocus()
        ttsController?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "telkit_tts_playback"
        const val NOTIFICATION_ID = 4070
        const val ACTION_START = "dev.tekin.telkit.action.TTS_START"
        const val ACTION_TOGGLE_PAUSE = "dev.tekin.telkit.action.TTS_TOGGLE_PAUSE"
        const val ACTION_CYCLE_TIMER = "dev.tekin.telkit.action.TTS_CYCLE_TIMER"
        const val ACTION_STOP = "dev.tekin.telkit.action.TTS_STOP"
    }
}

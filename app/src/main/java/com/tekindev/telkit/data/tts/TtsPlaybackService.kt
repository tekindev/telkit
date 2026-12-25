package com.tekindev.telkit.data.tts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.tekindev.telkit.MainActivity
import com.tekindev.telkit.R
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
        ContextCompat.startForegroundService(context, intent)
    }

    fun togglePause(context: Context) {
        val intent = Intent(context, TtsPlaybackService::class.java).apply {
            action = TtsPlaybackService.ACTION_TOGGLE_PAUSE
        }
        context.startService(intent)
    }

    fun cycleSleepTimer(context: Context) {
        val intent = Intent(context, TtsPlaybackService::class.java).apply {
            action = TtsPlaybackService.ACTION_CYCLE_TIMER
        }
        context.startService(intent)
    }

    fun stop(context: Context) {
        val intent = Intent(context, TtsPlaybackService::class.java).apply {
            action = TtsPlaybackService.ACTION_STOP
        }
        context.startService(intent)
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

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        ttsController = TelkitTtsController(
            context = applicationContext,
            onReadyChanged = { ready ->
                isEngineReady = ready
                if (ready && pendingSpeakAfterReady) {
                    pendingSpeakAfterReady = false
                    val s = TtsPlaybackHub.state.value
                    speakCurrent(s.chapterIndex, s.blockIndex)
                }
            },
            onBlockFinished = { utteranceId ->
                val state = TtsPlaybackHub.state.value
                if (!state.isActive || state.isPaused || !utteranceId.startsWith("svc_")) {
                    return@TelkitTtsController
                }
                val book = activeBook ?: return@TelkitTtsController
                val parts = utteranceId.removePrefix("svc_").split("_")
                val chIdx = parts.getOrNull(0)?.toIntOrNull() ?: return@TelkitTtsController
                val blkIdx = parts.getOrNull(1)?.toIntOrNull() ?: return@TelkitTtsController

                val chapter = book.chapters.getOrNull(chIdx)
                when {
                    chapter != null && blkIdx + 1 < chapter.blocks.size -> speakCurrent(chIdx, blkIdx + 1)
                    chIdx + 1 < book.chapters.size -> speakCurrent(chIdx + 1, 0)
                    else -> stopPlayback()
                }
            },
            onError = { err ->
                TtsPlaybackHub.updateState(TtsPlaybackHub.state.value.copy(errorMessage = err))
                stopPlayback()
            },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart()
            ACTION_TOGGLE_PAUSE -> handleTogglePause()
            ACTION_CYCLE_TIMER -> handleCycleTimer()
            ACTION_STOP -> stopPlayback()
        }
        return START_NOT_STICKY
    }

    private fun handleStart() {
        val req = TtsPlaybackHub.pendingRequest ?: run {
            stopPlayback()
            return
        }
        activeBook = req.book
        activeSettings = req.settings

        val chTitle = req.book.chapters.getOrNull(req.startChapter)?.title ?: req.bookTitle
        val initialTimerSec = req.timerOption.minutes * 60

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
            speakCurrent(req.startChapter, req.startBlock)
        } else {
            pendingSpeakAfterReady = true
        }
    }

    private fun handleTogglePause() {
        val state = TtsPlaybackHub.state.value
        if (!state.isActive) return
        val nextPaused = !state.isPaused
        TtsPlaybackHub.updateState(state.copy(isPaused = nextPaused))
        if (nextPaused) {
            ttsController?.stop()
        } else {
            speakCurrent(state.chapterIndex, state.blockIndex)
        }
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

    private fun speakCurrent(chapterIndex: Int, blockIndex: Int) {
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
                speakCurrent(chapterIndex, blockIndex + 1)
            } else if (chapterIndex + 1 < book.chapters.size) {
                speakCurrent(chapterIndex + 1, 0)
            } else {
                stopPlayback()
            }
            return
        }

        val nextState = TtsPlaybackHub.state.value.copy(
            chapterIndex = chapterIndex,
            blockIndex = blockIndex,
            chapterTitle = chapter.title,
        )
        TtsPlaybackHub.updateState(nextState)
        updateNotification(nextState)

        ttsController?.speak(
            text = text,
            settings = activeSettings,
            utteranceId = "svc_${chapterIndex}_${blockIndex}",
        )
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
                    stopPlayback()
                    break
                }
                if (remaining % 15 == 0) {
                    updateNotification(TtsPlaybackHub.state.value)
                }
            }
        }
    }

    private fun stopPlayback() {
        timerJob?.cancel()
        pendingSpeakAfterReady = false
        ttsController?.stop()
        TtsPlaybackHub.updateState(TtsPlaybackState())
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

package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.R
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

data class MatchAudioTrack(
    val resId: Int,
    val label: String
)

data class ChantStatus(
    val isActive: Boolean = false,
    val title: String = "",
    val repLabel: String = "",
    val currentLine: String = "",
    val isMuted: Boolean = false,
    val beatPulse: Float = 0f
)

/**
 * Plays the 9 bundled real stadium MP3 recordings sequentially during matches,
 * plus the trimmed 0:12-0:16 goal celebration audio on every CSIR goal followed
 * by a 0.5-second pause before automatically launching one of the 9 chants.
 */
class StadiumChantAudioEngine(context: Context) {

    private val appContext = context.applicationContext
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val random = Random(System.currentTimeMillis())

    private val playlist = listOf(
        MatchAudioTrack(
            resId = R.raw.audio_caudillos_clasico,
            label = "Los Caudillos · Previa Clásico"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_el_que_no_salta,
            label = "El Que No Salta · Vs. River"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_re_loco,
            label = "Re Loco Te Vengo a Ver"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_dale_le_fiesta,
            label = "El Parque Es Una Fiesta"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_los_caudillos,
            label = "Los Caudillos del Parque"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_llegando_monumental,
            label = "Los Caudillos · Llegando al Monumental"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_indep_caudillos,
            label = "Banda que Le Gusta Copar"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_un_minuto_silencio,
            label = "Un Minuto de Silencio"
        ),
        MatchAudioTrack(
            resId = R.raw.audio_alentando_afuera,
            label = "Alentando Desde Afuera"
        )
    )

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var mediaPlayer: MediaPlayer? = null
    private var goalPlayer: MediaPlayer? = null
    private var goalStopRunnable: Runnable? = null
    private var resumeChantRunnable: Runnable? = null
    private var goalClipStartedAtMs = 0L
    private var goalClipRemainingMs = GOAL_CLIP_DURATION_MS
    private var postGoalRemainingMs = POST_GOAL_DELAY_MS
    private var postGoalStartedAtMs = 0L
    private var playbackGeneration = 0L

    private var currentTrackIndex = 0
    @Volatile private var isActive = false
    @Volatile private var isPaused = false
    @Volatile private var isMuted = false
    @Volatile private var isPlayingGoal = false
    @Volatile private var isWaitingPostGoal = false
    @Volatile private var startTimeMs = 0L

    fun currentStatus(): ChantStatus {
        val active = isActive
        if (!active) {
            return ChantStatus(isActive = false, isMuted = isMuted)
        }
        if (isPlayingGoal) {
            return ChantStatus(
                isActive = true,
                title = "¡GOOOOOL DE CSIR!",
                repLabel = "0:12-0:16",
                currentLine = "Festejo en el Gargantini",
                isMuted = isMuted,
                beatPulse = if (!isPaused && !isMuted) 0.92f else 0f
            )
        }
        if (isWaitingPostGoal) {
            return ChantStatus(
                isActive = true,
                title = "CSIR 1913",
                repLabel = "",
                currentLine = "Preparando audio de la hinchada...",
                isMuted = isMuted,
                beatPulse = if (!isPaused && !isMuted) 0.22f else 0f
            )
        }
        val idx = currentTrackIndex.coerceIn(0, playlist.lastIndex)
        val track = playlist[idx]
        val pulse = if (!isPaused && !isMuted) {
            val t = (System.currentTimeMillis() - startTimeMs) / 1000.0
            (0.32f + 0.56f * abs(sin(t * 3.4)).toFloat()).coerceIn(0.2f, 0.92f)
        } else {
            0f
        }
        return ChantStatus(
            isActive = true,
            title = "Audio ${idx + 1}/${playlist.size}",
            repLabel = "",
            currentLine = track.label,
            isMuted = isMuted,
            beatPulse = pulse
        )
    }

    fun start() {
        synchronized(lock) {
            if (isActive && (mediaPlayer != null || goalPlayer != null || isWaitingPostGoal)) {
                setPausedLocked(false)
                return
            }
            playbackGeneration++
            cancelTimersLocked()
            isActive = true
            isPaused = false
            isPlayingGoal = false
            isWaitingPostGoal = false
            currentTrackIndex = 0
            startTimeMs = System.currentTimeMillis()
            playTrackLocked(currentTrackIndex)
        }
    }

    fun setPaused(paused: Boolean) {
        synchronized(lock) {
            setPausedLocked(paused)
        }
    }

    private fun setPausedLocked(paused: Boolean) {
        if (isPaused == paused) return
        isPaused = paused
        val now = System.currentTimeMillis()
        if (isPlayingGoal) {
            val gp = goalPlayer
            if (paused) {
                val elapsed = (now - goalClipStartedAtMs).coerceAtLeast(0L)
                goalClipRemainingMs = (goalClipRemainingMs - elapsed).coerceAtLeast(100L)
                goalStopRunnable?.let { mainHandler.removeCallbacks(it) }
                goalStopRunnable = null
                try {
                    if (gp?.isPlaying == true) gp.pause()
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to pause goal audio", t)
                }
            } else if (isActive && gp != null) {
                try {
                    if (!gp.isPlaying) gp.start()
                    goalClipStartedAtMs = now
                    scheduleGoalCutoffLocked(playbackGeneration, goalClipRemainingMs)
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to resume goal audio", t)
                }
            }
            return
        }
        if (isWaitingPostGoal) {
            if (paused) {
                val elapsed = (now - postGoalStartedAtMs).coerceAtLeast(0L)
                postGoalRemainingMs = (postGoalRemainingMs - elapsed).coerceAtLeast(0L)
                resumeChantRunnable?.let { mainHandler.removeCallbacks(it) }
                resumeChantRunnable = null
            } else if (isActive) {
                postGoalStartedAtMs = now
                schedulePostGoalResumeLocked(playbackGeneration, postGoalRemainingMs)
            }
            return
        }
        val player = mediaPlayer ?: return
        try {
            if (paused) {
                if (player.isPlaying) player.pause()
            } else if (isActive && !player.isPlaying) {
                player.start()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to toggle pause", t)
        }
    }

    fun toggleMute(): Boolean {
        synchronized(lock) {
            val nowMuted = !isMuted
            isMuted = nowMuted
            val vol = if (nowMuted) 0f else 1f
            try {
                mediaPlayer?.setVolume(vol, vol)
                goalPlayer?.setVolume(vol, vol)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to update volume", t)
            }
            return nowMuted
        }
    }

    /**
     * Plays the trimmed 0:12-0:16 goal celebration clip automatically when CSIR scores,
     * waits exactly 0.5 seconds after it ends, then starts one of the 9 stadium chant audios.
     */
    fun triggerCsirGoalAudio() {
        synchronized(lock) {
            if (!isActive) return
            val gen = ++playbackGeneration
            cancelTimersLocked()
            releasePlayerLocked()
            releaseGoalPlayerLocked()

            isPlayingGoal = true
            isWaitingPostGoal = false
            goalClipRemainingMs = GOAL_CLIP_DURATION_MS
            postGoalRemainingMs = POST_GOAL_DELAY_MS

            try {
                val afd = appContext.resources.openRawResourceFd(R.raw.audio_goal_csir) ?: run {
                    onGoalClipFinishedLocked(gen)
                    return
                }
                val player = MediaPlayer()
                afd.use {
                    player.setAudioAttributes(audioAttributes)
                    player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                    player.prepare()
                }
                val vol = if (isMuted) 0f else 1f
                player.setVolume(vol, vol)
                player.setOnCompletionListener {
                    synchronized(lock) {
                        onGoalClipFinishedLocked(gen)
                    }
                }
                player.setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "Goal MediaPlayer error what=$what extra=$extra")
                    synchronized(lock) {
                        onGoalClipFinishedLocked(gen)
                    }
                    true
                }
                goalPlayer = player
                if (!isPaused) {
                    goalClipStartedAtMs = System.currentTimeMillis()
                    player.start()
                    scheduleGoalCutoffLocked(gen, GOAL_CLIP_DURATION_MS)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to play CSIR goal audio", t)
                onGoalClipFinishedLocked(gen)
            }
        }
    }

    private fun scheduleGoalCutoffLocked(gen: Long, delayMs: Long) {
        goalStopRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            synchronized(lock) {
                if (gen != playbackGeneration || !isActive || !isPlayingGoal || isPaused) return@synchronized
                onGoalClipFinishedLocked(gen)
            }
        }
        goalStopRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun onGoalClipFinishedLocked(gen: Long) {
        if (gen != playbackGeneration || !isActive || !isPlayingGoal) return
        goalStopRunnable?.let { mainHandler.removeCallbacks(it) }
        goalStopRunnable = null
        releaseGoalPlayerLocked()
        isPlayingGoal = false
        isWaitingPostGoal = true
        postGoalRemainingMs = POST_GOAL_DELAY_MS
        if (!isPaused) {
            postGoalStartedAtMs = System.currentTimeMillis()
            schedulePostGoalResumeLocked(gen, POST_GOAL_DELAY_MS)
        }
    }

    private fun schedulePostGoalResumeLocked(gen: Long, delayMs: Long) {
        resumeChantRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            synchronized(lock) {
                if (gen != playbackGeneration || !isActive || !isWaitingPostGoal || isPaused) return@synchronized
                isWaitingPostGoal = false
                resumeChantRunnable = null
                currentTrackIndex = pickNextRandomTrackIndex()
                startTimeMs = System.currentTimeMillis()
                playTrackLocked(currentTrackIndex)
            }
        }
        resumeChantRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun pickNextRandomTrackIndex(): Int {
        if (playlist.size <= 1) return 0
        var candidate = random.nextInt(playlist.size)
        if (candidate == currentTrackIndex) {
            candidate = (candidate + 1 + random.nextInt(playlist.size - 1)) % playlist.size
        }
        return candidate
    }

    /**
     * Kept for API compatibility. Intentionally silent so the goal clip only plays on CSIR goals.
     */
    fun triggerGoalFanfare() {
        // Silent outside CSIR goals
    }

    fun skipToNextChant() {
        synchronized(lock) {
            if (!isActive) return
            playbackGeneration++
            cancelTimersLocked()
            releaseGoalPlayerLocked()
            isPlayingGoal = false
            isWaitingPostGoal = false
            currentTrackIndex = (currentTrackIndex + 1) % playlist.size
            startTimeMs = System.currentTimeMillis()
            playTrackLocked(currentTrackIndex)
        }
    }

    fun stop() {
        synchronized(lock) {
            playbackGeneration++
            cancelTimersLocked()
            isActive = false
            isPaused = false
            isPlayingGoal = false
            isWaitingPostGoal = false
            releaseGoalPlayerLocked()
            releasePlayerLocked()
        }
    }

    fun release() {
        stop()
    }

    private fun cancelTimersLocked() {
        goalStopRunnable?.let { mainHandler.removeCallbacks(it) }
        goalStopRunnable = null
        resumeChantRunnable?.let { mainHandler.removeCallbacks(it) }
        resumeChantRunnable = null
    }

    private fun playTrackLocked(index: Int) {
        releasePlayerLocked()
        if (!isActive) return
        val gen = playbackGeneration
        val track = playlist[index.coerceIn(0, playlist.lastIndex)]
        try {
            val afd = appContext.resources.openRawResourceFd(track.resId) ?: return
            val player = MediaPlayer()
            afd.use {
                player.setAudioAttributes(audioAttributes)
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                player.prepare()
            }
            val vol = if (isMuted) 0f else 1f
            player.setVolume(vol, vol)
            player.setOnCompletionListener {
                synchronized(lock) {
                    if (gen != playbackGeneration || !isActive || isPlayingGoal || isWaitingPostGoal) return@synchronized
                    currentTrackIndex = (currentTrackIndex + 1) % playlist.size
                    playTrackLocked(currentTrackIndex)
                }
            }
            player.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "MediaPlayer error what=$what extra=$extra on ${track.label}")
                synchronized(lock) {
                    if (gen == playbackGeneration && isActive && !isPlayingGoal && !isWaitingPostGoal) {
                        currentTrackIndex = (currentTrackIndex + 1) % playlist.size
                        releasePlayerLocked()
                    }
                }
                true
            }
            mediaPlayer = player
            if (!isPaused) {
                player.start()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to play ${track.label}", t)
            releasePlayerLocked()
        }
    }

    private fun releasePlayerLocked() {
        val player = mediaPlayer ?: return
        mediaPlayer = null
        try {
            player.setOnCompletionListener(null)
            player.setOnErrorListener(null)
            if (player.isPlaying) player.stop()
        } catch (_: Throwable) {
        }
        try {
            player.reset()
            player.release()
        } catch (_: Throwable) {
        }
    }

    private fun releaseGoalPlayerLocked() {
        val player = goalPlayer ?: return
        goalPlayer = null
        try {
            player.setOnCompletionListener(null)
            player.setOnErrorListener(null)
            if (player.isPlaying) player.stop()
        } catch (_: Throwable) {
        }
        try {
            player.reset()
            player.release()
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val TAG = "CsirMatchAudio"
        // Exact length of the trimmed 0:12 - 0:16 goal audio clip
        private const val GOAL_CLIP_DURATION_MS = 4_000L
        // Exact 0.5-second silence lap before resuming one of the 9 chants
        private const val POST_GOAL_DELAY_MS = 500L
    }
}

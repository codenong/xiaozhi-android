package com.codenong.xiaozhi.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.PowerManager
import android.util.Log

data class MusicPlaybackState(
    val title: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false
)

class MusicPlayer(
    private val context: Context,
    private val onStateChanged: (MusicPlaybackState) -> Unit,
    private val onPlaybackCompleted: () -> Unit = {}
) {
    private var mediaPlayer: MediaPlayer? = null
    private var currentUrl: String? = null
    private var currentTitle: String? = null
    private var lastPositionMs: Int = 0
    private var isPrepared: Boolean = false
    private var isBuffering: Boolean = false
    private var deferredStart: Boolean = false
    private var pausedByUserOrChat: Boolean = false
    @Volatile
    private var isDucked: Boolean = false
    @Volatile
    private var duckedVolume: Float = 0.15f

    @Synchronized
    fun play(url: String, title: String?, deferStart: Boolean, seekToMs: Int = 0) {
        stopInternal(notify = false)
        currentUrl = url
        currentTitle = title?.takeIf { it.isNotBlank() } ?: "在线音乐"
        lastPositionMs = seekToMs
        isPrepared = false
        isBuffering = true
        deferredStart = deferStart
        pausedByUserOrChat = false
        Log.i(TAG, "play(title=$currentTitle, defer=$deferStart, url=$url)")
        notifyState()

        val mp = MediaPlayer()
        mediaPlayer = mp
        mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
        mp.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        )
        mp.setOnPreparedListener { player ->
            synchronized(this) {
                if (mediaPlayer !== player) return@setOnPreparedListener
                Log.i(TAG, "onPrepared: title=$currentTitle, deferredStart=$deferredStart")
                isPrepared = true
                isBuffering = false
                if (lastPositionMs > 0) {
                    runCatching { player.seekTo(lastPositionMs) }
                    lastPositionMs = 0
                }
                val vol = if (isDucked) duckedVolume else 1.0f
                runCatching { player.setVolume(vol, vol) }
                if (!deferredStart && !pausedByUserOrChat) {
                    runCatching { player.start() }
                        .onFailure { Log.e(TAG, "MediaPlayer start failed: ${it.message}", it) }
                }
                notifyState()
            }
        }
        mp.setOnCompletionListener { player ->
            synchronized(this) {
                if (mediaPlayer !== player) return@setOnCompletionListener
                stopInternal(notify = true)
            }
            onPlaybackCompleted()
        }
        mp.setOnErrorListener { player, what, extra ->
            Log.w(TAG, "MediaPlayer error: what=$what extra=$extra")
            synchronized(this) {
                if (mediaPlayer === player) {
                    stopInternal(notify = true)
                }
            }
            true
        }
        runCatching {
            val headers = mapOf(
                "User-Agent" to "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            )
            mp.setDataSource(context, Uri.parse(url), headers)
            mp.prepareAsync()
        }.onFailure { err ->
            Log.e(TAG, "Failed to prepare audio URL: ${err.message}", err)
            stopInternal(notify = true)
        }
    }

    @Synchronized
    fun hasDeferredStart(): Boolean = deferredStart && mediaPlayer != null

    @Synchronized
    fun startDeferred() {
        if (!deferredStart) return
        deferredStart = false
        val mp = mediaPlayer ?: return
        if (isPrepared && !pausedByUserOrChat) {
            runCatching { mp.start() }
                .onFailure { Log.e(TAG, "startDeferred failed: ${it.message}", it) }
            notifyState()
        }
    }

    @Synchronized
    fun pause(): Boolean {
        val mp = mediaPlayer ?: return false
        pausedByUserOrChat = true
        deferredStart = false
        if (isDucked) {
            isDucked = false
            runCatching { mp.setVolume(1.0f, 1.0f) }
        }
        if (isPrepared && mp.isPlaying) {
            lastPositionMs = runCatching { mp.currentPosition }.getOrDefault(0)
            runCatching { mp.pause() }
                .onFailure { Log.w(TAG, "pause failed: ${it.message}", it) }
            notifyState()
            return true
        }
        notifyState()
        return false
    }

    @Synchronized
    fun resume(): Boolean {
        val url = currentUrl
        val title = currentTitle
        val mp = mediaPlayer
        if (mp == null) {
            if (!url.isNullOrBlank()) {
                play(url, title, deferStart = false, seekToMs = lastPositionMs)
                return true
            }
            return false
        }
        pausedByUserOrChat = false
        deferredStart = false
        if (isDucked) {
            isDucked = false
        }
        runCatching { mp.setVolume(1.0f, 1.0f) }
        if (!isPrepared) {
            notifyState()
            return true
        }
        if (!mp.isPlaying) {
            val started = runCatching {
                mp.start()
                mp.isPlaying
            }.onFailure { err ->
                Log.w(TAG, "resume start failed, will re-prepare: ${err.message}", err)
            }.getOrDefault(false)

            if (!started && !url.isNullOrBlank()) {
                play(url, title, deferStart = false, seekToMs = lastPositionMs)
                return true
            }
            notifyState()
            return started
        }
        notifyState()
        return true
    }

    @Synchronized
    fun setDuckedVolumePercent(percent: Int) {
        duckedVolume = percent.coerceIn(5, 50) / 100f
        if (isDucked) {
            runCatching { mediaPlayer?.setVolume(duckedVolume, duckedVolume) }
        }
    }

    @Synchronized
    fun setDucked(ducked: Boolean) {
        if (isDucked == ducked) return
        isDucked = ducked
        val vol = if (ducked) duckedVolume else 1.0f
        runCatching { mediaPlayer?.setVolume(vol, vol) }
        Log.i(TAG, if (ducked) "Music ducked to ${(duckedVolume * 100).toInt()}% volume" else "Music restored to 100% volume")
    }

    @Synchronized
    fun isPausedWithTrack(): Boolean = pausedByUserOrChat && !currentUrl.isNullOrBlank()

    @Synchronized
    fun isActive(): Boolean {
        val mp = mediaPlayer ?: return false
        return isBuffering || deferredStart || (isPrepared && mp.isPlaying)
    }

    @Synchronized
    fun stop() {
        stopInternal(notify = true)
    }

    @Synchronized
    fun release() {
        stopInternal(notify = false)
    }

    private fun stopInternal(notify: Boolean) {
        val mp = mediaPlayer
        mediaPlayer = null
        currentUrl = null
        currentTitle = null
        lastPositionMs = 0
        isPrepared = false
        isBuffering = false
        deferredStart = false
        pausedByUserOrChat = false
        isDucked = false
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        if (notify) {
            notifyState()
        }
    }

    private fun notifyState() {
        val playing = isPrepared && (mediaPlayer?.isPlaying == true)
        onStateChanged(
            MusicPlaybackState(
                title = currentTitle,
                isPlaying = playing,
                isBuffering = isBuffering
            )
        )
    }

    companion object {
        private const val TAG = "MusicPlayer"
    }
}

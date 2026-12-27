package com.aven.feature.chat

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import java.io.File

/**
 * Minimal voice-note recorder (m4a/AAC via MediaRecorder). No mixing,
 * no effects — the UI polls [amplitude] for a simple level meter.
 */
class VoiceRecorder(context: Context) {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    @Suppress("DEPRECATION")
    fun start(): Boolean {
        return runCatching {
            val dir = File(appContext.cacheDir, "voice").apply { mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val created = MediaRecorder()
            created.setAudioSource(MediaRecorder.AudioSource.MIC)
            created.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            created.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            created.setAudioEncodingBitRate(128_000)
            created.setAudioSamplingRate(44_100)
            created.setOutputFile(file.absolutePath)
            created.prepare()
            created.start()
            recorder = created
            currentFile = file
            startedAtMs = System.currentTimeMillis()
            true
        }.getOrDefault(false)
    }

    fun amplitude(): Int = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)

    fun elapsedMs(): Long =
        if (startedAtMs == 0L) 0L else (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)

    /** Stops and returns the recorded file, or null if nothing usable. */
    fun stop(): File? {
        val active = recorder ?: return null
        recorder = null
        val file = currentFile
        currentFile = null
        startedAtMs = 0L
        return runCatching {
            active.stop()
            active.release()
            file?.takeIf { it.exists() && it.length() > 0L }
        }.recoverCatching {
            runCatching { active.release() }
            file
        }.getOrNull()
    }

    fun cancel() {
        val active = recorder
        recorder = null
        val file = currentFile
        currentFile = null
        startedAtMs = 0L
        runCatching { active?.stop() }
        runCatching { active?.release() }
        runCatching { file?.delete() }
    }
}

/**
 * Single shared player: only one voice note plays at a time (the ViewModel
 * swaps the data source per message). Platform MediaPlayer only — no new
 * dependency for a few dozen lines of playback control.
 */
class VoicePlayer {
    // Lazy so plain JVM unit tests (android.jar stubs throw on MediaPlayer
    // construction) never initialize a real player unless playback is used.
    private var playerInstance: MediaPlayer? = null
    private var loadedSource: String? = null

    var onCompletion: (() -> Unit)? = null

    private fun player(): MediaPlayer = playerInstance ?: MediaPlayer().also { created ->
        created.setOnCompletionListener { onCompletion?.invoke() }
        playerInstance = created
    }

    fun load(source: String) {
        runCatching {
            val target = player()
            target.reset()
            target.setDataSource(source)
            target.prepare()
            loadedSource = source
        }
    }

    fun isLoadedWith(source: String): Boolean = loadedSource == source

    fun play() { runCatching { playerInstance?.start() } }
    fun pause() { runCatching { playerInstance?.pause() } }
    fun isPlaying(): Boolean = runCatching { playerInstance?.isPlaying }.getOrNull() ?: false
    fun positionMs(): Long =
        runCatching { playerInstance?.currentPosition?.toLong() }.getOrNull() ?: 0L
    fun durationMs(): Long =
        (runCatching { playerInstance?.duration?.toLong() }.getOrNull() ?: 0L).coerceAtLeast(0L)
    fun seekTo(ms: Long) { runCatching { playerInstance?.seekTo(ms.toInt()) } }

    fun setSpeed(speed: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        runCatching { playerInstance?.playbackParams = PlaybackParams().setSpeed(speed) }
    }

    fun release() {
        runCatching { playerInstance?.release() }
        playerInstance = null
        loadedSource = null
    }
}

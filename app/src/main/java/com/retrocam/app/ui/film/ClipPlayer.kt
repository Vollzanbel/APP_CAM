package com.retrocam.app.ui.film

import android.content.Context
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.util.Log
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.retrocam.app.storage.frame
import com.retrocam.app.video.ClipPart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Plays a video on a surface that belongs to somebody else, again and again from the beginning to the end of its [part].
 * It pauses when the [owner] leaves the screen. Only for the main thread.
 */
@Stable
internal class ClipPlayer(context: Context, source: Uri, private val owner: LifecycleOwner, private val onBroken: () -> Unit = {}) {

    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it < 0) pause() }
        .build()
    private val player = MediaPlayer()
    private var isReady = false
    private var isReleased = false

    /** The player is on its way to a place, and [next] is where it goes after that. */
    private var isWinding = false
    private var next: Long? = null

    var isPlaying by mutableStateOf(false)
        private set

    /** Microseconds since the start of the video. */
    var place by mutableLongStateOf(0L)
        private set

    var part = ClipPart(0L, Long.MAX_VALUE)

    var speed = 1f
        set(value) {
            field = value
            if (isPlaying && isReady) keepSpeed()
        }

    var volume = 1f
        set(value) {
            field = value
            if (!isReleased) player.setVolume(value, value)
        }

    private val leaving = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) pause() }

    init {
        player.setAudioAttributes(attributes)
        player.setOnPreparedListener {
            isReady = true
            val first = next ?: place
            next = null
            wind(first)
            if (isPlaying) go()
        }
        player.setOnSeekCompleteListener {
            isWinding = false
            next?.let {
                next = null
                wind(it)
            }
        }
        player.setOnCompletionListener {
            if (isPlaying) {
                wind(part.from)
                go()
            }
        }
        player.setOnErrorListener { _, what, extra ->
            fail(IllegalStateException("Player error $what, $extra"))
            true
        }
        owner.lifecycle.addObserver(leaving)
        try {
            player.setDataSource(context, source)
            player.prepareAsync()
        } catch (t: Throwable) {
            fail(t)
        }
    }

    private fun fail(error: Throwable) {
        Log.w(TAG, "A video cannot be played", error)
        isPlaying = false
        isReady = false
        onBroken()
    }

    /** Where the pictures go; null takes the surface away. */
    fun show(surface: Surface?) {
        if (isReleased) return
        player.setSurface(surface)
        if (surface != null && isReady) wind(place)
    }

    fun toggle() = if (isPlaying) pause() else play()

    fun play() {
        if (isPlaying || isReleased) return
        audio?.requestAudioFocus(focus)
        if (place < part.from || place >= part.until - NEAR) wind(part.from)
        isPlaying = true
        if (isReady) go()
    }

    fun pause() {
        if (!isPlaying) return
        isPlaying = false
        if (isReady) player.pause()
        audio?.abandonAudioFocusRequest(focus)
    }

    private fun go() {
        player.start()
        keepSpeed()
    }

    /** Setting a speed also starts a player that stands still. */
    private fun keepSpeed() {
        runCatching { player.playbackParams = PlaybackParams().setSpeed(speed.coerceIn(SLOWEST, FASTEST)).setAudioFallbackMode(PlaybackParams.AUDIO_FALLBACK_MODE_MUTE) }
            .onFailure { Log.w(TAG, "This phone does not play at speed $speed", it) }
    }

    /** Goes to another [place] and shows its picture. */
    fun wind(place: Long) {
        this.place = place
        if (!isReady || isWinding) {
            next = place
        } else {
            isWinding = true
            player.seekTo(place / 1_000L, MediaPlayer.SEEK_CLOSEST)
        }
    }

    /** Looks where the player is. See [FollowClip]. */
    fun follow() {
        if (!isPlaying || !isReady || isWinding) return
        place = player.currentPosition * 1_000L
        if (place >= part.until) wind(part.from)
    }

    fun release() {
        if (isReleased) return
        pause()
        isReleased = true
        isReady = false
        owner.lifecycle.removeObserver(leaving)
        player.release()
    }

    private companion object {
        const val TAG = "ClipPlayer"
        const val NEAR = 60_000L
        const val SLOWEST = 0.1f
        const val FASTEST = 8f
    }
}

/** Keeps [ClipPlayer.place] up to date, and the screen awake, as long as the video plays. */
@Composable
internal fun FollowClip(player: ClipPlayer) {
    KeepAwake(player.isPlaying)
    LaunchedEffect(player, player.isPlaying) {
        while (player.isPlaying) {
            player.follow()
            delay(FOLLOW_MS)
        }
    }
}

/** Takes [count] small pictures from the whole length of a video and hands them over one by one. */
internal suspend fun clipFrames(context: Context, source: Uri, length: Long, count: Int, onFrame: (Int, Bitmap) -> Unit) = withContext(Dispatchers.IO) {
    val reader = MediaMetadataRetriever()
    try {
        reader.setDataSource(context, source)
        for (index in 0 until count) {
            ensureActive()
            val frame = reader.frame(length * (2 * index + 1) / (2 * count), STRIP_EDGE_PX) ?: continue
            withContext(Dispatchers.Main) { onFrame(index, frame) }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (t: Exception) {
        Log.w("ClipFrames", "The strip of a video stays empty", t)
    } finally {
        runCatching { reader.release() }
    }
}

private const val FOLLOW_MS = 40L
private const val STRIP_EDGE_PX = 160

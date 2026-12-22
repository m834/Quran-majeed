package app.quranmajeed.audio

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.quranmajeed.data.Reciter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackState(
    val surah: Int = 0,
    val ayah: Int = 0,
    val lastAyah: Int = 0,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val repeatEach: Int = 1,
    val reciter: Reciter = Reciter.ALL.first(),
    val error: String? = null,
    val loop: Boolean = false,
    val firstAyah: Int = 1,
) {
    val active: Boolean get() = surah != 0
}

/**
 * Plays a surah ayah by ayah, so the reader can highlight the current ayah.
 * Each ayah can repeat [PlaybackState.repeatEach] times, which helps memorisation.
 */
class RecitationPlayer(context: Context) {

    private val player = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(playing = isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.value = _state.value.copy(buffering = playbackState == Player.STATE_BUFFERING)
                if (playbackState == Player.STATE_ENDED) _state.value = _state.value.copy(playing = false)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val ayah = mediaItem?.mediaId?.substringAfter(':')?.substringBefore('#')?.toIntOrNull() ?: return
                _state.value = _state.value.copy(ayah = ayah, error = null)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _state.value = _state.value.copy(playing = false, error = "Could not play. Check your connection.")
            }
        })
    }

    /** Start [surah] at [fromAyah] and continue to the end of the surah. */
    fun play(surah: Int, fromAyah: Int, ayahCount: Int, reciter: Reciter, repeatEach: Int = _state.value.repeatEach) =
        playRange(surah, fromAyah, ayahCount, reciter, repeatEach, loop = false)

    /** Play ayahs [fromAyah]..[toAyah], each [repeatEach] times; with [loop], start the passage again at the end (hifz). */
    fun playRange(surah: Int, fromAyah: Int, toAyah: Int, reciter: Reciter, repeatEach: Int, loop: Boolean) {
        val ayahCount = toAyah
        player.repeatMode = if (loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        val items = buildList {
            for (a in fromAyah..ayahCount) repeat(repeatEach) { r ->
                add(MediaItem.Builder().setMediaId("$surah:$a#$r").setUri(reciter.ayahUrl(surah, a)).build())
            }
        }
        _state.value = PlaybackState(surah, fromAyah, ayahCount, true, true, repeatEach, reciter, loop = loop, firstAyah = if (loop) fromAyah else 1)
        player.setMediaItems(items)
        player.prepare()
        player.play()
    }

    fun toggle() {
        if (!_state.value.active) return
        if (player.isPlaying) player.pause() else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0, 0)
            player.play()
        }
    }

    fun next() = jump(+1)

    fun previous() = jump(-1)

    private fun jump(delta: Int) {
        val s = _state.value
        if (!s.active) return
        val target = (s.ayah + delta).coerceIn(s.firstAyah, s.lastAyah)
        val index = (0 until player.mediaItemCount).firstOrNull {
            player.getMediaItemAt(it).mediaId.startsWith("${s.surah}:$target#")
        } ?: return
        player.seekTo(index, 0)
        player.play()
    }

    fun setRepeat(times: Int) {
        val s = _state.value
        _state.value = s.copy(repeatEach = times)
        if (s.active) playRange(s.surah, if (s.loop) s.firstAyah else s.ayah, s.lastAyah, s.reciter, times, s.loop)
    }

    fun stop() {
        player.stop()
        player.clearMediaItems()
        _state.value = PlaybackState(repeatEach = _state.value.repeatEach)
    }
}

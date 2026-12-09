package app.babilon.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

/** State and commands for one embedded YouTube player. */
@Stable
class PlayerController {
    var player: YouTubePlayer? by mutableStateOf(null)
        internal set
    var positionMs by mutableLongStateOf(0L)
        internal set
    var isPlaying by mutableStateOf(false)
        internal set
    var error by mutableStateOf<String?>(null)
        internal set

    /** When set, playback pauses once it reaches this position (for playing one phrase). */
    internal var stopAtMs: Long? = null

    fun seekTo(ms: Long, play: Boolean = true) {
        stopAtMs = null
        player?.seekTo(ms / 1000f)
        if (play) player?.play()
    }

    fun playSegment(startMs: Long, endMs: Long) {
        stopAtMs = endMs
        player?.seekTo(startMs / 1000f)
        player?.play()
    }

    /** Loads [videoId] at [startMs], plays it and pauses at [endMs]. Works across videos. */
    fun loadSegment(videoId: String, startMs: Long, endMs: Long) {
        stopAtMs = endMs
        player?.loadVideo(videoId, startMs / 1000f)
    }

    fun pause() = player?.pause()
    fun play() = player?.play()
    fun togglePlay() = if (isPlaying) pause() else play()
}

/**
 * The official YouTube IFrame player in a WebView.
 * Changing [videoId] loads the new video without recreating the view. With a null [videoId]
 * the caller drives the player itself (see [PlayerController.loadSegment]).
 */
@Composable
fun YouTubePlayerHost(
    videoId: String?,
    startMs: Long,
    controller: PlayerController,
    modifier: Modifier = Modifier,
    autoplay: Boolean = false,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentVideo by rememberUpdatedState(videoId)
    val currentStart by rememberUpdatedState(startMs)
    val loaded = remember { mutableStateOf<String?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            YouTubePlayerView(context).apply {
                enableAutomaticInitialization = false
                lifecycle.addObserver(this)
                val options = IFramePlayerOptions.Builder(context)
                    .controls(1)
                    .rel(0)
                    .ivLoadPolicy(3)
                    .ccLoadPolicy(0)
                    .fullscreen(0)
                    .build()
                initialize(object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        controller.player = youTubePlayer
                        controller.error = null
                        val id = currentVideo ?: return
                        if (autoplay) youTubePlayer.loadVideo(id, currentStart / 1000f)
                        else youTubePlayer.cueVideo(id, currentStart / 1000f)
                        loaded.value = id
                    }

                    override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                        val ms = (second * 1000).toLong()
                        controller.positionMs = ms
                        val stop = controller.stopAtMs
                        if (stop != null && ms >= stop) {
                            controller.stopAtMs = null
                            youTubePlayer.pause()
                        }
                    }

                    override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
                        controller.isPlaying = state == PlayerConstants.PlayerState.PLAYING
                        if (state == PlayerConstants.PlayerState.PLAYING) controller.error = null
                    }

                    override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                        controller.error = when (error) {
                            PlayerConstants.PlayerError.VIDEO_NOT_FOUND -> "El video no existe o es privado"
                            PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
                                "El autor no permite ver este video fuera de YouTube"
                            else -> "No se pudo reproducir (¿sin conexión?)"
                        }
                    }
                }, true, options)
            }
        },
        onRelease = { view ->
            lifecycle.removeObserver(view)
            view.release()
            controller.player = null
            controller.isPlaying = false
        },
    )

    LaunchedEffect(videoId, startMs, controller.player) {
        val player = controller.player ?: return@LaunchedEffect
        if (videoId == null) return@LaunchedEffect
        if (loaded.value != videoId) {
            if (autoplay) player.loadVideo(videoId, startMs / 1000f) else player.cueVideo(videoId, startMs / 1000f)
            loaded.value = videoId
        }
    }
}

package io.github.lector81.suplus.ui

import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C as M
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import android.content.Context
import kotlinx.coroutines.delay
import javax.net.SocketFactory

/** Odtwarzacz strumienia z konsoli: RTP wewnatrz szyfrowanego polaczenia, bez dzwieku i z malym buforem, zeby obraz byl biezacy. */
@OptIn(UnstableApi::class)
internal fun livePlayer(context: Context, url: String, sockets: SocketFactory): ExoPlayer =
    ExoPlayer.Builder(context)
        .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(1000, 5000, 250, 500).build())
        .build().apply {
            trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(M.TRACK_TYPE_AUDIO, true).build()
            setMediaSource(RtspMediaSource.Factory().setSocketFactory(sockets).setForceUseRtpTcp(true).setTimeoutMs(10_000).createMediaSource(MediaItem.fromUri(url)))
            playWhenReady = true
        }

/** Obraz na zywo. Do pierwszej klatki jest niewidoczny, wiec widac pod nim zdjecie. [onPlaying] mowi, czy film naprawde idzie. */
@Composable
internal fun LiveVideo(url: String, sockets: SocketFactory, onPlaying: (Boolean) -> Unit, onFailed: (String) -> Unit) {
    val context = LocalContext.current
    val view = remember { TextureView(context) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var shown by remember { mutableStateOf(false) }
    var ratio by remember { mutableStateOf(16f / 9f) }
    val playing by rememberUpdatedState(onPlaying)
    val failed by rememberUpdatedState(onFailed)
    // dziala takze po schowaniu aplikacji: wtedy strumien od razu sie konczy
    LifecycleStartEffect(url) {
        val p = livePlayer(context, url, sockets)
        p.addListener(object : Player.Listener {
            override fun onRenderedFirstFrame() { shown = true; playing(true) }
            override fun onVideoSizeChanged(size: VideoSize) { if (size.width > 0 && size.height > 0) ratio = size.width * size.pixelWidthHeightRatio / size.height }
            override fun onPlayerError(error: PlaybackException) { android.util.Log.w("Suplus", "kamera na zywo: ${error.errorCodeName}"); failed(why(error)) }
        })
        p.setVideoTextureView(view)
        p.prepare()
        player = p
        onStopOrDispose {
            player = null
            shown = false
            p.release()
            playing(false)
        }
    }
    // strumien moze zamilknac bez bledu; opoznienie nadrabiamy lekkim przyspieszeniem
    LaunchedEffect(player) {
        val p = player ?: return@LaunchedEffect
        var last = -1L
        var still = 0
        while (true) {
            delay(1000)
            still = if (p.currentPosition == last) still + 1 else 0
            last = p.currentPosition
            if (still >= STALL || p.playbackState == Player.STATE_ENDED) { failed("Strumień nie przysyła obrazu."); return@LaunchedEffect }
            p.setPlaybackSpeed(if (p.totalBufferedDuration > LATE_MS) 1.15f else 1f)
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView({ view }, Modifier.aspectRatio(ratio).alpha(if (shown) 1f else 0f))
    }
}

/** Powod bledu na ekran, bez adresu strumienia, bo ten dziala jak haslo do obrazu. */
@OptIn(UnstableApi::class)
internal fun why(e: PlaybackException): String {
    val root = generateSequence<Throwable>(e) { it.cause }.take(8).last()
    val text = root.message.orEmpty().replace(Regex("""(?i)rtsps?://\S+"""), "[adres]").replace(Regex("""\s+"""), " ").take(140)
    return "${e.errorCodeName.removePrefix("ERROR_CODE_")}: ${root.javaClass.simpleName} $text".trim()
}

private const val STALL = 12
private const val LATE_MS = 1500L

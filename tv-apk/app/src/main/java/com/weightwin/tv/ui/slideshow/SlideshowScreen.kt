package com.weightwin.tv.ui.slideshow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.view.TextureView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.weightwin.tv.ui.theme.DarkBackground
import com.weightwin.tv.ui.theme.GoldAccent
import com.weightwin.tv.viewmodel.MainViewModel

private fun String.isVideo() =
    contains(".mp4", ignoreCase = true) ||
    contains(".webm", ignoreCase = true) ||
    contains(".mov", ignoreCase = true)

@Composable
fun SlideshowScreen(vm: MainViewModel) {
    val state by vm.slideshow.collectAsState()
    var cornerTaps by remember { mutableStateOf(0) }
    var lastTapMs by remember { mutableStateOf(0L) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    color = GoldAccent,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            state.playlist.isEmpty() -> {
                Text(
                    text = "No ads configured.\nOpen Settings (tap screen 5x) to add Socket IP",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp)
                )
            }

            else -> {
                val item = state.playlist[state.currentIndex]
                if (item.imageUrl.isVideo()) {
                    VideoPlayer(url = item.imageUrl, modifier = Modifier.fillMaxSize())
                } else {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Invisible overlay — 5 taps anywhere within 4 s → Settings
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    val now = System.currentTimeMillis()
                    if (now - lastTapMs > 4_000L) cornerTaps = 0
                    lastTapMs = now
                    cornerTaps++
                    if (cornerTaps >= 5) {
                        cornerTaps = 0
                        vm.navigateToSettings()
                    }
                }
        )
    }
}

@Composable
private fun VideoPlayer(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val exoPlayer = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }
    // TextureView (not SurfaceView) so graphicsLayer rotation in MainActivity applies correctly.
    // SurfaceView composites on its own hardware layer and ignores Compose transforms.
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { exoPlayer.setVideoTextureView(it) }
        },
        modifier = modifier
    )
}

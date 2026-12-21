package com.weightwin.tv.ui.celebration

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaPlayer
import android.net.Uri
import com.weightwin.tv.data.SupabaseRepository
import java.io.File
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview as ComposePreview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weightwin.tv.R
import com.weightwin.tv.ui.theme.BibimBeige
import com.weightwin.tv.ui.theme.BibimGreen
import com.weightwin.tv.ui.theme.BibimOrange
import com.weightwin.tv.ui.theme.SeedSansFamily
import com.weightwin.tv.viewmodel.MainViewModel
import kotlinx.coroutines.delay

@Composable
fun CelebrationScreen(vm: MainViewModel, guessedWeight: Double) {
    val totalSeconds by vm.winnerDuration.collectAsState()
    val totalBowls by vm.totalBowlsGiven.collectAsState()
    var remaining by remember(totalSeconds) { mutableStateOf(totalSeconds) }
    var paused by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val mediaPlayer = remember {
        val cached = File(context.filesDir, SupabaseRepository.SOUND_FILE)
        if (cached.exists()) {
            MediaPlayer.create(context, Uri.fromFile(cached))
        } else {
            MediaPlayer.create(context, R.raw.celebration)
        }?.apply {
            setOnCompletionListener { it.release() }
            start()
        }
    }
    LaunchedEffect(paused) {
        if (paused) mediaPlayer?.pause() else if (mediaPlayer?.isPlaying == false) mediaPlayer.start()
    }
    DisposableEffect(Unit) {
        onDispose { mediaPlayer?.release() }
    }

    val progressFraction by animateFloatAsState(
        targetValue = if (totalSeconds > 0) remaining.toFloat() / totalSeconds.toFloat() else 0f,
        animationSpec = tween(durationMillis = 980),
        label = "countdown_progress"
    )

    LaunchedEffect(totalSeconds) {
        remaining = totalSeconds
        while (remaining > 0) {
            delay(1_000L)
            if (!paused) remaining--
        }
        vm.onCelebrationComplete()
    }

    CelebrationContent(
        totalBowls = totalBowls,
        remaining = remaining,
        progressFraction = progressFraction,
        paused = paused,
        onPauseToggle = { paused = !paused }
    )
}

@Composable
private fun CelebrationContent(
    totalBowls: Int,
    remaining: Int,
    progressFraction: Float,
    paused: Boolean,
    onPauseToggle: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .background(BibimBeige)
    ) {
        val s = this.maxHeight.value / 900f

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // ── HEADER ───────────────────────────────────────────────────────
            Box(
                modifier = Modifier.weight(0.20f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                BibimDeliHeader()
            }

            // ── CONTENT ──────────────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .weight(0.78f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                // ── CONGRATULATIONS ───────────────────────────────────────────
                Box(
                    modifier = Modifier.weight(0.04f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CONGRATULATIONS!",
                        fontFamily = SeedSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = BibimOrange,
                        fontSize = (34 * s).sp,
                        textAlign = TextAlign.Center
                    )
                }

                // ── ANOTHER FREE BOWL AWARDED! ────────────────────────────────
                Box(
                    modifier = Modifier.weight(0.11f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ANOTHER FREE\nBOWL AWARDED!",
                        fontFamily = SeedSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = BibimGreen,
                        fontSize = (28 * s).sp,
                        lineHeight = (31 * s).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = (16 * s).dp)
                    )
                }

                // ── CAMERA PREVIEW ────────────────────────────────────────────
                // BlendMode.Clear punches a transparent hole through the BibimBeige
                // layer, revealing the full-screen camera streaming underneath in NavGraph.
                Box(
                    modifier = Modifier
                        .weight(0.30f)
                        .fillMaxWidth()
                        .padding(horizontal = (45 * s).dp, vertical = (8 * s).dp)
                ) {
                    if (LocalInspectionMode.current) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape((24 * s).dp))
                                .background(Color(0xFF444444))
                        )
                    } else {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape((24 * s).dp))
                        ) {
                            drawRect(color = Color.Black, blendMode = BlendMode.Clear)
                        }
                    }
                    Image(
                        painter = painterResource(R.drawable.bowl_icon),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size((150 * s).dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = (40 * s).dp, y = (40 * s).dp)
                    )
                }

                // ── COUNTER ───────────────────────────────────────────────────
                Column(
                    modifier = Modifier.weight(0.19f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "WE'VE OFFICIALLY GIVEN AWAY:",
                        fontFamily = SeedSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = BibimGreen,
                        fontSize = (21 * s).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = (5 * s).dp)
                    )
                    Text(
                        text = "$totalBowls",
                        fontFamily = SeedSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = BibimOrange,
                        fontSize = (120 * s).sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.offset(y = (-25 * s).dp)
                    )
                }

                // ── DIVIDER + LABELS ──────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-25 * s).dp)
                        .padding(horizontal = (18 * s).dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    HorizontalDivider(
                        color = BibimGreen,
                        thickness = (5 * s).dp,
                        modifier = Modifier.fillMaxWidth(0.85f)
                    )
                    Spacer(Modifier.height((4 * s).dp))
                    Text(
                        text = "FREE BOWLS TO DATE",
                        fontFamily = SeedSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = BibimGreen,
                        fontSize = (26 * s).sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height((10 * s).dp))
                    Text(
                        text = "Guesses apply strictly to denominations of 5 grams. \nCashier will deduct 150g of free rice prior to weighing.",
                        fontFamily = SeedSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = BibimGreen.copy(alpha = 1.0f),
                        fontSize = (11 * s).sp,
                        lineHeight = (17 * s).sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height((14 * s).dp))
                    Row(
                        modifier = Modifier
                            .background(BibimGreen, RoundedCornerShape(50))
                            .padding(horizontal = (16 * s).dp, vertical = (6 * s).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((6 * s).dp)
                    ) {
                        Box(modifier = Modifier.size((20 * s).dp).background(BibimBeige, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Image(painter = painterResource(R.drawable.ic_facebook), contentDescription = "Facebook",
                                colorFilter = ColorFilter.tint(BibimGreen), modifier = Modifier.size((12 * s).dp))
                        }
                        Box(modifier = Modifier.size((20 * s).dp).background(BibimBeige, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Image(painter = painterResource(R.drawable.ic_instagram), contentDescription = "Instagram",
                                colorFilter = ColorFilter.tint(BibimGreen), modifier = Modifier.size((12 * s).dp))
                        }
                        Text(text = "bibimdeli", fontFamily = SeedSansFamily, fontWeight = FontWeight.Bold, color = BibimBeige, fontSize = (12 * s).sp)
                        Spacer(Modifier.width((6 * s).dp))
                        Box(modifier = Modifier.size((20 * s).dp).background(BibimBeige, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Image(painter = painterResource(R.drawable.ic_tiktok), contentDescription = "TikTok",
                                colorFilter = ColorFilter.tint(BibimGreen), modifier = Modifier.size((12 * s).dp))
                        }
                        Text(text = "bibimdeli.sg", fontFamily = SeedSansFamily, fontWeight = FontWeight.Bold, color = BibimBeige, fontSize = (12 * s).sp)
                    }
                }

            }

            // ── FOOTER ────────────────────────────────────────────────────────
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier.weight(0.01f).fillMaxWidth(),
                color = BibimOrange,
                trackColor = BibimGreen.copy(alpha = 0.2f)
            )
        }

        // Hold button — top-right corner, lets you freeze the screen for a photo
        androidx.compose.material3.IconButton(
            onClick = onPauseToggle,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding((12 * s).dp)
                .background(
                    color = if (paused) BibimOrange else Color.Black.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(50)
                )
        ) {
            Text(
                text = if (paused) "▶" else "⏸",
                color = Color.White,
                fontSize = (18 * s).sp
            )
        }

        ConfettiAnimation(modifier = Modifier.fillMaxSize())
    }
}

// ── Header ───────────────────────────────────────────────────────────────────

@Composable
private fun BibimDeliHeader() {
    Image(
        painter = painterResource(R.drawable.bibim_deli_logo),
        contentDescription = "Bibim Deli",
        contentScale = ContentScale.Fit,
        alignment = Alignment.TopCenter,
        colorFilter = ColorFilter.tint(BibimBeige, BlendMode.Multiply),
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 4.dp)
    )
}



@OptIn(ExperimentalCamera2Interop::class)
internal fun resolveUsbCameraSelector(context: Context): CameraSelector {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    val externalId = manager.cameraIdList.firstOrNull { id ->
        manager.getCameraCharacteristics(id)
            .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_EXTERNAL
    }
    return if (externalId != null) {
        CameraSelector.Builder()
            .addCameraFilter { infos ->
                infos.filter { Camera2CameraInfo.from(it).cameraId == externalId }
            }
            .build()
    } else {
        CameraSelector.DEFAULT_BACK_CAMERA
    }
}

// ── Preview ───────────────────────────────────────────────────────────────────

@ComposePreview(showBackground = true, widthDp = 412, heightDp = 900)
@Composable
private fun CelebrationScreenPreview() {
    CelebrationContent(
        totalBowls = 800,
        remaining = 30,
        progressFraction = 0.75f,
        paused = false,
        onPauseToggle = {}
    )
}

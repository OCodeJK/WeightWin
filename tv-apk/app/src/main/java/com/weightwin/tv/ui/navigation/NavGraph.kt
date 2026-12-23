package com.weightwin.tv.ui.navigation

import kotlin.math.roundToInt
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.weightwin.tv.ui.camera.CameraTestScreen
import com.weightwin.tv.ui.camera.UsbCameraController
import com.weightwin.tv.ui.celebration.CelebrationCameraWindowProbe
import com.weightwin.tv.ui.celebration.CelebrationScreen
import com.weightwin.tv.ui.settings.SettingsScreen
import com.weightwin.tv.ui.slideshow.SlideshowScreen
import com.weightwin.tv.viewmodel.AppScreen
import com.weightwin.tv.viewmodel.MainViewModel

@Composable
fun NavGraph(vm: MainViewModel = viewModel()) {
    val screen by vm.screen.collectAsState()
    val cameraZoom by vm.cameraZoom.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner
    val density = LocalDensity.current

    val cameraView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    // Keeps the USB camera streaming all day: reconnects after drops and errors.
    // A restart (only needed if the camera comes back under an unknown ID) is
    // allowed only while the slideshow is showing, never during a celebration.
    val latestScreen by rememberUpdatedState(screen)
    DisposableEffect(lifecycleOwner) {
        val controller = UsbCameraController(
            context = context,
            lifecycleOwner = lifecycleOwner,
            previewView = cameraView,
            canRestartApp = { latestScreen is AppScreen.Slideshow },
        )
        controller.start()
        onDispose { controller.stop() }
    }

    // Where the celebration screen's camera window is, in this layout's pixels.
    // Measured once (and again if the layout size changes) by an invisible copy of
    // the celebration layout, then kept up to date by the real celebration screen.
    var cameraWindow by remember { mutableStateOf<Rect?>(null) }
    var layoutSize by remember { mutableStateOf(IntSize.Zero) }
    val onCameraWindow: (Rect) -> Unit = { if (it != cameraWindow) cameraWindow = it }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged {
                if (it != layoutSize) {
                    layoutSize = it
                    cameraWindow = null
                }
            }
    ) {
        if (cameraWindow == null) CelebrationCameraWindowProbe(onCameraWindow)

        // The camera streams all the time and is only shown or hidden with alpha, so
        // it appears instantly on a win. It sits exactly behind the celebration
        // window (2px larger on each side, hidden under the window's edge, so no gap
        // shows), filling it with the camera's whole picture. Test Camera shows it
        // full screen instead.
        val window = cameraWindow
        val placement = if (screen is AppScreen.CameraTest || window == null) {
            Modifier.fillMaxSize()
        } else {
            val edge = 2f
            Modifier
                .offset { IntOffset((window.left - edge).roundToInt(), (window.top - edge).roundToInt()) }
                .size(
                    with(density) { (window.width + 2 * edge).toDp() },
                    with(density) { (window.height + 2 * edge).toDp() },
                )
        }
        AndroidView(
            factory = { cameraView },
            modifier = placement
                .clipToBounds()
                .graphicsLayer {
                    alpha = if (screen is AppScreen.Celebration || screen is AppScreen.CameraTest) 1f else 0f
                    // Digital zoom from Settings: enlarge the picture around its centre;
                    // clipToBounds above crops what falls outside the camera's area.
                    scaleX = cameraZoom
                    scaleY = cameraZoom
                }
        )

        when (val s = screen) {
            is AppScreen.Slideshow -> SlideshowScreen(vm)
            is AppScreen.Celebration -> CelebrationScreen(vm, s.guessedWeight, onCameraWindow)
            is AppScreen.Settings -> SettingsScreen(vm)
            is AppScreen.CameraTest -> CameraTestScreen(vm)
        }
    }
}

package com.weightwin.tv.ui.navigation

import android.view.TextureView
import android.view.View
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.weightwin.tv.ui.camera.CameraTestScreen
import com.weightwin.tv.ui.camera.UsbCameraController
import com.weightwin.tv.ui.camera.UvcCameraController
import com.weightwin.tv.ui.camera.shouldUseUvcCamera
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

    // TV boxes list the USB webcam in Android's camera system (CameraX). Tablets such
    // as Xiaomi's don't, so there the app talks to the webcam over USB itself.
    val useUvc = remember { shouldUseUvcCamera(context) }
    val cameraView: View = remember {
        if (useUvc) {
            TextureView(context)
        } else {
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        }
    }

    // Keeps the USB camera streaming all day: reconnects after drops and errors.
    // A restart (only needed if the camera comes back under an unknown ID) is
    // allowed only while the slideshow is showing, never during a celebration.
    val latestScreen by rememberUpdatedState(screen)
    DisposableEffect(lifecycleOwner) {
        if (useUvc) {
            val controller = UvcCameraController(cameraView as TextureView)
            controller.start()
            onDispose { controller.stop() }
        } else {
            val controller = UsbCameraController(
                context = context,
                lifecycleOwner = lifecycleOwner,
                previewView = cameraView as PreviewView,
                canRestartApp = { latestScreen is AppScreen.Slideshow },
            )
            controller.start()
            onDispose { controller.stop() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Camera always streams at full resolution — alpha hides/shows it instantly
        // without any surface reconfiguration, eliminating the delay
        AndroidView(
            factory = { cameraView },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .graphicsLayer {
                    alpha = if (screen is AppScreen.Celebration || screen is AppScreen.CameraTest) 1f else 0f
                    // Digital zoom from Settings: enlarge the picture around its centre;
                    // clipToBounds above crops what falls outside the screen.
                    scaleX = cameraZoom
                    scaleY = cameraZoom
                }
        )

        when (val s = screen) {
            is AppScreen.Slideshow -> SlideshowScreen(vm)
            is AppScreen.Celebration -> CelebrationScreen(vm, s.guessedWeight)
            is AppScreen.Settings -> SettingsScreen(vm)
            is AppScreen.CameraTest -> CameraTestScreen(vm)
        }
    }
}

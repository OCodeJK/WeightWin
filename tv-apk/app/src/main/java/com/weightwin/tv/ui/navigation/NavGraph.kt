package com.weightwin.tv.ui.navigation

import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.weightwin.tv.ui.camera.CameraTestScreen
import com.weightwin.tv.ui.celebration.CelebrationScreen
import com.weightwin.tv.ui.celebration.resolveUsbCameraSelector
import com.weightwin.tv.ui.settings.SettingsScreen
import com.weightwin.tv.ui.slideshow.SlideshowScreen
import com.weightwin.tv.viewmodel.AppScreen
import com.weightwin.tv.viewmodel.MainViewModel

@OptIn(ExperimentalCamera2Interop::class)
@Composable
fun NavGraph(vm: MainViewModel = viewModel()) {
    val screen by vm.screen.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner

    val cameraView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            val selector = resolveUsbCameraSelector(context)
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(cameraView.surfaceProvider)
            }
            try {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
            } catch (_: Exception) {}
        }, ContextCompat.getMainExecutor(context))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Camera always streams at full resolution — alpha hides/shows it instantly
        // without any surface reconfiguration, eliminating the delay
        AndroidView(
            factory = { cameraView },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (screen is AppScreen.Celebration || screen is AppScreen.CameraTest) 1f else 0f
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

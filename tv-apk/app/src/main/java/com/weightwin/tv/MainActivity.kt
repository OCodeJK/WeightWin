package com.weightwin.tv

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.weightwin.tv.viewmodel.MainViewModel
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.weightwin.tv.ui.navigation.NavGraph
import com.weightwin.tv.ui.theme.WeightWinTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        configureFullscreen()
        requestCameraPermission()

        setContent {
            WeightWinTheme {
                val vm: MainViewModel = viewModel()
                val displayRotation by vm.displayRotation.collectAsState()

                Box(modifier = Modifier.fillMaxSize()) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val screenWidth = maxWidth
                        val screenHeight = maxHeight

                        when (displayRotation) {
                            0 -> NavGraph(vm)
                            180 -> {
                                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = 180f }) {
                                    NavGraph(vm)
                                }
                            }
                            else -> { // 90 or 270 — swap layout dims, center, rotate to fill screen
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .wrapContentSize(Alignment.Center)
                                ) {
                                    Box(
                                        Modifier
                                            .requiredSize(width = screenHeight, height = screenWidth)
                                            .graphicsLayer { rotationZ = displayRotation.toFloat() }
                                    ) {
                                        NavGraph(vm)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun configureFullscreen() {
        // Keep display on at all times
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Edge-to-edge — Compose handles insets
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        // Hide status bar + navigation bar
        controller.hide(WindowInsetsCompat.Type.systemBars())
        // Show transiently on swipe (immersive sticky equivalent)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQUEST_CAMERA)
        }
    }

    companion object {
        private const val REQUEST_CAMERA = 100
    }
}

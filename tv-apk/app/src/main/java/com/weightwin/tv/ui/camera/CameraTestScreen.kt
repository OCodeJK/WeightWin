package com.weightwin.tv.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weightwin.tv.viewmodel.MainViewModel
import kotlinx.coroutines.delay

private const val TEST_SECONDS = 15

@Composable
fun CameraTestScreen(vm: MainViewModel) {
    val cameraZoom by vm.cameraZoom.collectAsState()
    val usbStatus by UvcCameraController.status.collectAsState()
    var secondsLeft by remember { mutableStateOf(TEST_SECONDS) }

    // Restarts whenever the zoom changes, so the test stays open while adjusting.
    LaunchedEffect(cameraZoom) {
        secondsLeft = TEST_SECONDS
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        vm.onCameraTestComplete()
    }

    // Fully transparent — the full-screen camera from NavGraph shows through underneath
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(24.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "Camera Test  ·  closing in ${secondsLeft}s",
                color = Color.White,
                fontSize = 15.sp
            )
        }

        // Direct USB webcam progress (tablets), so problems can be read off the screen.
        usbStatus?.let { status ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(24.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(text = status, color = Color.White, fontSize = 15.sp)
            }
        }

        CameraZoomControl(
            zoom = cameraZoom,
            onZoomChange = vm::setCameraZoom,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

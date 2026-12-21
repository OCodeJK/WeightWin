package com.weightwin.tv.ui.camera

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weightwin.tv.data.SettingsRepository.Companion.CAMERA_ZOOM_STEP
import com.weightwin.tv.data.SettingsRepository.Companion.MAX_CAMERA_ZOOM
import com.weightwin.tv.data.SettingsRepository.Companion.MIN_CAMERA_ZOOM
import java.util.Locale

/** − / value / + / Reset buttons for the camera's digital zoom. */
@Composable
fun CameraZoomControl(
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonColors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = { onZoomChange(zoom - CAMERA_ZOOM_STEP) },
            enabled = zoom > MIN_CAMERA_ZOOM,
            colors = buttonColors,
        ) { Text("−", fontSize = 18.sp) }

        Text(
            text = String.format(Locale.US, "%.1fx", zoom),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(64.dp),
        )

        OutlinedButton(
            onClick = { onZoomChange(zoom + CAMERA_ZOOM_STEP) },
            enabled = zoom < MAX_CAMERA_ZOOM,
            colors = buttonColors,
        ) { Text("+", fontSize = 18.sp) }

        OutlinedButton(
            onClick = { onZoomChange(MIN_CAMERA_ZOOM) },
            enabled = zoom != MIN_CAMERA_ZOOM,
            colors = buttonColors,
        ) { Text("Reset", fontSize = 16.sp) }
    }
}

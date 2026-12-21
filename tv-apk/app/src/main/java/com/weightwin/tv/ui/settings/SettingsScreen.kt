package com.weightwin.tv.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.weightwin.tv.data.SettingsRepository
import com.weightwin.tv.ui.camera.CameraZoomControl
import com.weightwin.tv.ui.theme.DarkBackground
import com.weightwin.tv.ui.theme.GoldAccent
import com.weightwin.tv.viewmodel.MainViewModel

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val repo = remember { SettingsRepository(context) }
    val isSyncing by vm.isSyncing.collectAsState()
    val displayRotation by vm.displayRotation.collectAsState()
    val cameraZoom by vm.cameraZoom.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(680.dp)
                .padding(40.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "WeightWin TV — Settings",
                color = GoldAccent,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )

            HorizontalDivider(color = GoldAccent.copy(alpha = 0.25f))

            Spacer(modifier = Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Button(
                    onClick = { vm.onSettingsSaved() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent)
                ) {
                    Text("Save & Apply", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }

                OutlinedButton(
                    onClick = { vm.testWin() },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldAccent)
                ) {
                    Text("Test Win", fontSize = 16.sp)
                }

                OutlinedButton(
                    onClick = { vm.navigateToCameraTest() },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("Test Camera", fontSize = 16.sp)
                }

                OutlinedButton(
                    onClick = { vm.navigateBack() },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                ) {
                    Text("Cancel", fontSize = 16.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedButton(
                    onClick = { vm.syncData() },
                    enabled = !isSyncing,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldAccent)
                ) {
                    Text(if (isSyncing) "Syncing…" else "Sync from Cloud", fontSize = 16.sp)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Display Rotation",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { deg ->
                        val isSelected = displayRotation == deg
                        OutlinedButton(
                            onClick = { vm.setDisplayRotation(deg) },
                            colors = if (isSelected)
                                ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color.Black)
                            else
                                ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text(
                                text = "${deg}°",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Camera Zoom  ·  press Test Camera to adjust while watching the picture",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                CameraZoomControl(zoom = cameraZoom, onZoomChange = vm::setCameraZoom)
            }
        }
    }
}

@Composable
private fun SettingField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    Column {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = VisualTransformation.None,
            placeholder = {
                Text(placeholder, color = Color.White.copy(alpha = 0.25f), fontSize = 14.sp)
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = GoldAccent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                cursorColor = GoldAccent,
                focusedLabelColor = GoldAccent
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
        )
    }
}

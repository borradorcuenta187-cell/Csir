package com.example.engine3d

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.data.CameraPreset
import com.example.game.MatchSimulationState

@Composable
fun StadiumGLViewport(
    spec: StadiumRenderSpec,
    matchState: MatchSimulationState,
    cameraPresetTrigger: Pair<CameraPreset, Int>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(Color(0xFF1B5E20)),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "3D desactivado para prueba", color = Color.White)
    }
}


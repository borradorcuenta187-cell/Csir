package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.Club2027
import com.example.data.Liga2027Data
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BanderazoOverlay(
    club: Club2027,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var elapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            elapsedMs = now - start
        }
    }

    val sample = Liga2027Data.sampleBanderazo(elapsedMs, 0)
    val remainingSec = ((Liga2027Data.BANDERAZO_FIREWORKS_MS - elapsedMs).coerceAtLeast(0L) / 1000L)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            for (layer in 0 until 7) {
                val drift = sin(elapsedMs * 0.0009f + layer * 1.1f) * w * 0.08f
                val cx = w * (0.12f + layer * 0.13f) + drift
                val cy = h * (0.28f + (layer % 2) * 0.12f)
                val radius = w * 0.28f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xAA0D47A1),
                            Color(0x661976D2),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = radius
                    ),
                    radius = radius,
                    center = Offset(cx, cy)
                )
            }

            val rows = 4
            val cols = 28
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val idx = r * cols + c
                    val fan = Liga2027Data.sampleBanderazo(elapsedMs, idx)
                    val baseX = (c + 0.5f) / cols * w + fan.crowdSwayX * 2.4f
                    val baseY = h * (0.26f + r * 0.045f) + fan.crowdJumpY * 2.1f
                    val dotColor = if ((r + c) % 2 == 0) Color(club.primaryHex) else Color(club.secondaryHex)
                    drawCircle(color = dotColor, radius = 8f, center = Offset(baseX, baseY))
                }
            }

            if (sample.fireworksFromBothEnds) {
                val endCenters = listOf(w * 0.14f, w * 0.86f)
                val burstProgress = (elapsedMs % 1400L) / 1400f
                val burstColors = listOf(
                    Color(0xFF42A5F5),
                    Color(0xFFFFFFFF),
                    Color(0xFFFFD54F),
                    Color(0xFF90CAF9)
                )
                endCenters.forEachIndexed { endIdx, originX ->
                    val originY = h * (0.18f + (endIdx % 2) * 0.04f)
                    val sparks = 22
                    for (s in 0 until sparks) {
                        val angle = (2.0 * PI * s / sparks) + endIdx * 0.3
                        val dist = burstProgress * (w * 0.16f) * (0.65f + (s % 3) * 0.2f)
                        val sx = originX + (cos(angle) * dist).toFloat()
                        val sy = originY + (sin(angle) * dist).toFloat() + burstProgress * burstProgress * 55f
                        drawCircle(
                            color = burstColors[s % burstColors.size].copy(alpha = (1f - burstProgress).coerceIn(0f, 1f)),
                            radius = 5f * (1f - burstProgress * 0.5f),
                            center = Offset(sx, sy)
                        )
                    }
                }
            }
        }

        Button(
            onClick = onFinish,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC0D47A1)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        ) {
            val label = if (sample.fireworksFromBothEnds) {
                "Banderazo ${club.shortName} · Fuegos ${remainingSec}s (Salir)"
            } else {
                "Banderazo ${club.shortName} · Humo azul (Salir)"
            }
            Text(text = label, color = Color.White)
        }
    }
}

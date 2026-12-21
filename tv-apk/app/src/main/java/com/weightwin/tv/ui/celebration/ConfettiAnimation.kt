package com.weightwin.tv.ui.celebration

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.random.Random

private data class Particle(
    val startX: Float,   // 0..1 normalised
    val startY: Float,   // 0..1 normalised (negative = above screen)
    val speedX: Float,
    val speedY: Float,
    val width: Float,
    val height: Float,
    val rotationOffset: Float,
    val rotationSpeed: Float,
    val color: Color
)

private val CONFETTI_COLORS = listOf(
    Color(0xFFF5C518),  // gold
    Color(0xFF22E87A),  // green
    Color(0xFFFF4444),  // red
    Color(0xFF4488FF),  // blue
    Color(0xFFFF88CC),  // pink
    Color(0xFFFFFFFF),  // white
    Color(0xFFFF9900),  // orange
)

@Composable
fun ConfettiAnimation(modifier: Modifier = Modifier) {
    val rng = remember { Random(42) }
    val particles = remember {
        List(180) {
            Particle(
                startX = rng.nextFloat(),
                startY = -rng.nextFloat() * 0.6f,
                speedX = (rng.nextFloat() - 0.5f) * 0.12f,
                speedY = rng.nextFloat() * 0.18f + 0.08f,
                width = rng.nextFloat() * 14f + 6f,
                height = rng.nextFloat() * 6f + 3f,
                rotationOffset = rng.nextFloat() * 360f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 240f,
                color = CONFETTI_COLORS[rng.nextInt(CONFETTI_COLORS.size)]
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "confetti")
    // t cycles 0→1 every 6 seconds; each particle uses its own phase from startY/startX
    val t by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_000, easing = LinearEasing)
        ),
        label = "t"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        particles.forEach { p ->
            // Each particle has its own phase offset so they don't all start together
            val phase = (t + p.startX * 0.7f + p.startY * 0.3f + 1f) % 1f
            val px = ((p.startX + p.speedX * phase * 6f) % 1f + 1f) % 1f * w
            val py = ((p.startY + p.speedY * phase * 6f) % 1.3f + 1.3f) % 1.3f * h - h * 0.15f
            val rotation = p.rotationOffset + p.rotationSpeed * phase * 6f

            withTransform({
                translate(px, py)
                rotate(rotation, pivot = Offset(p.width / 2f, p.height / 2f))
            }) {
                drawRect(
                    color = p.color,
                    topLeft = Offset.Zero,
                    size = Size(p.width, p.height),
                    alpha = 0.88f
                )
            }
        }
    }
}

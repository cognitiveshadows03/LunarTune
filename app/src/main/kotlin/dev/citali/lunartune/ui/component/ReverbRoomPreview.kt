/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package dev.citali.lunartune.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dev.citali.lunartune.LocalAnimationsDisabled

/**
 * The room the music is in, drawn as sound moving away from the speaker.
 *
 * The arcs grow out of the middle and fade as they go, the way a voice spreads
 * in a room. The size of the room and how much of it is damped decide how far
 * the arcs travel and how quickly they fade.
 */
@Composable
fun ReverbRoomPreview(
    roomSize: Float,
    damping: Float,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val animationsDisabled = LocalAnimationsDisabled.current
    val transition =
        rememberInfiniteTransition(
            label = "reverb-room",
        )
    val animatedPhase by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 2600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "reverb-room-phase",
        )
    // With the animations turned off the room is drawn once and stays as it is.
    val phase = if (animationsDisabled) 0.35f else animatedPhase

    val waveColor = Color.White
    val boxColor = Color.White

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(boxColor.copy(alpha = 0.04f)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width * 0.42f
            val centerY = size.height * 0.5f
            val maxRadius = size.width * 0.55f

            // The speaker at the front of the room.
            drawCircle(
                color = waveColor.copy(alpha = if (isEnabled) 0.9f else 0.35f),
                radius = 4.dp.toPx(),
                center = Offset(centerX - maxRadius * 0.62f, centerY),
            )

            val arcs = 5
            val reach = maxRadius * (0.45f + roomSize.coerceIn(0f, 1f) * 0.55f)
            for (index in 0 until arcs) {
                val start = (phase + index.toFloat() / arcs) % 1f
                val radius = reach * start
                val fade = (1f - start) * (1f - start)
                // A damped room swallows the sound faster, so its arcs are fainter.
                val alpha = fade * (0.55f - damping.coerceIn(0f, 1f) * 0.35f)
                if (alpha <= 0.01f) continue
                drawCircle(
                    color = waveColor.copy(alpha = if (isEnabled) alpha else alpha * 0.35f),
                    radius = radius,
                    center = Offset(centerX, centerY),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // The far wall of the room.
            drawLine(
                color = waveColor.copy(alpha = 0.25f),
                start = Offset(centerX + maxRadius * 0.18f, size.height * 0.14f),
                end = Offset(centerX + maxRadius * 0.18f, size.height * 0.86f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.OrbState
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.CobaltGlow
import com.example.ui.theme.CrimsonStop
import com.example.ui.theme.ElectricTeal
import com.example.ui.theme.EmeraldLive

@Composable
fun JarvisOrb(
    orbState: OrbState,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb_anim")

    val rotationOuter by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    OrbState.THINKING -> 2200
                    OrbState.LISTENING -> 3200
                    OrbState.SPEAKING -> 3800
                    OrbState.STOPPED -> 20000
                    else -> 8000
                },
                easing = LinearEasing
            )
        ),
        label = "outer_ring"
    )

    val rotationInner by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (orbState) {
                    OrbState.THINKING -> 1600
                    OrbState.LISTENING -> 2600
                    else -> 5500
                },
                easing = LinearEasing
            )
        ),
        label = "inner_ring"
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val animatedRms by animateFloatAsState(
        targetValue = if (orbState == OrbState.LISTENING || orbState == OrbState.SPEAKING) rmsLevel else 0f,
        label = "rms_level"
    )

    val primaryGlow: Color = when (orbState) {
        OrbState.LISTENING -> EmeraldLive
        OrbState.THINKING -> AmberCaution
        OrbState.SPEAKING -> ElectricTeal
        OrbState.WAKE_WORD_STANDBY -> CobaltGlow
        OrbState.STOPPED -> CrimsonStop
        OrbState.IDLE -> ArcCyan
    }

    val stateLabel = when (orbState) {
        OrbState.IDLE -> "STANDBY"
        OrbState.WAKE_WORD_STANDBY -> "HEY JARVIS"
        OrbState.LISTENING -> "LISTENING"
        OrbState.THINKING -> "PROCESSING"
        OrbState.SPEAKING -> "SPEAKING"
        OrbState.STOPPED -> "STOPPED"
    }

    val orbDescription = stringResource(R.string.cd_jarvis_orb)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(164.dp)
                .testTag("jarvis_orb_button")
                .semantics { contentDescription = orbDescription }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = 82.dp),
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(164.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension / 2f
                val voiceBoost = animatedRms * 12.dp.toPx()

                // Ambient radial aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.34f),
                            primaryGlow.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = maxRadius * pulse
                    ),
                    radius = maxRadius,
                    center = center
                )

                // Outer segmented arc reactor ring
                val outerR = maxRadius * 0.82f + voiceBoost * 0.35f
                val outerStroke = 3.dp.toPx()
                for (i in 0 until 3) {
                    drawArc(
                        color = primaryGlow.copy(alpha = 0.85f),
                        startAngle = rotationOuter + i * 120f,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(center.x - outerR, center.y - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                    )
                }

                // Middle counter-rotating ring
                val midR = maxRadius * 0.64f + voiceBoost * 0.25f
                for (i in 0 until 4) {
                    drawArc(
                        color = CobaltGlow.copy(alpha = 0.75f),
                        startAngle = rotationInner + i * 90f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = Offset(center.x - midR, center.y - midR),
                        size = Size(midR * 2f, midR * 2f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Core energy sphere
                val coreR = maxRadius * 0.42f * pulse + voiceBoost * 0.4f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.88f),
                            primaryGlow.copy(alpha = 0.9f),
                            primaryGlow.copy(alpha = 0.22f)
                        ),
                        center = center,
                        radius = coreR
                    ),
                    radius = coreR,
                    center = center
                )

                // Crisp inner HUD ring
                drawCircle(
                    color = primaryGlow.copy(alpha = 0.95f),
                    radius = maxRadius * 0.46f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        Text(
            text = stateLabel,
            style = MaterialTheme.typography.labelMedium,
            color = primaryGlow,
            modifier = Modifier.padding(bottom = 2.dp)
        )
    }
}

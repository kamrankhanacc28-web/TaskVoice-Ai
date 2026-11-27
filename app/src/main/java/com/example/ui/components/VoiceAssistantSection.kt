package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.TaskVoiceTheme
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun VoiceAssistantSection(
    userName: String,
    isListening: Boolean,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "voice_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening) 950 else 2800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.ai_voice_assistant_title),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (isListening) {
                stringResource(R.string.listening_prompt)
            } else {
                stringResource(R.string.how_can_i_help_format, userName)
            },
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(98.dp),
            contentAlignment = Alignment.Center
        ) {
            // Glowing symmetric audio waveform visualization
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                val centerY = size.height / 2f
                val centerX = size.width / 2f
                val micRadiusPx = 38.dp.toPx()

                // Soft cyan horizontal glow behind waveform
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            colors.cyanGlow.copy(alpha = 0.10f),
                            colors.electricBlueBright.copy(alpha = 0.24f),
                            colors.cyanGlow.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(0f, centerY - 22.dp.toPx()),
                    size = Size(size.width, 44.dp.toPx())
                )

                // Thin baseline glow streaks extending to edges
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            colors.cyanGlow.copy(alpha = 0.65f),
                            colors.cyanGlow.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(0f, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = 1.5.dp.toPx()
                )

                // Symmetric vertical waveform bars on left & right of mic circle
                val barWeights = floatArrayOf(
                    0.85f, 0.55f, 0.96f, 0.70f, 0.42f, 0.80f, 0.58f, 0.34f,
                    0.50f, 0.28f, 0.42f, 0.22f, 0.30f, 0.16f, 0.20f, 0.12f
                )
                val barSpacing = 5.6.dp.toPx()
                val barWidth = 2.6.dp.toPx()
                val maxHalfHeight = size.height * 0.44f
                val amplitudeBoost = if (isListening) 1.0f else 0.78f

                barWeights.forEachIndexed { index, baseWeight ->
                    val xDist = micRadiusPx + 6.dp.toPx() + index * barSpacing
                    if (centerX - xDist > 8.dp.toPx()) {
                        val pulse = 0.84f + 0.16f * sin(wavePhase + index * 0.55f)
                        val halfH = (baseWeight * maxHalfHeight * pulse * amplitudeBoost)
                            .coerceAtLeast(3.dp.toPx())
                        val alpha = (1f - (index.toFloat() / barWeights.size) * 0.55f).coerceIn(0.25f, 1f)
                        val barBrush = Brush.verticalGradient(
                            colors = listOf(
                                colors.cyanGlow.copy(alpha = alpha * 0.45f),
                                colors.cyanGlow.copy(alpha = alpha),
                                colors.electricBlueBright.copy(alpha = alpha),
                                colors.cyanGlow.copy(alpha = alpha * 0.45f)
                            ),
                            startY = centerY - halfH,
                            endY = centerY + halfH
                        )

                        // Left bar
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(centerX - xDist - barWidth / 2f, centerY - halfH),
                            size = Size(barWidth, halfH * 2f),
                            cornerRadius = CornerRadius(barWidth, barWidth)
                        )
                        // Right bar
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(centerX + xDist - barWidth / 2f, centerY - halfH),
                            size = Size(barWidth, halfH * 2f),
                            cornerRadius = CornerRadius(barWidth, barWidth)
                        )
                    }
                }
            }

            // Central glowing mic button
            val micCd = stringResource(R.string.cd_voice_mic_button)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(66.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = CircleShape,
                        ambientColor = colors.cyanGlow,
                        spotColor = colors.electricBlueBright
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                colors.electricBlue.copy(alpha = if (isListening) 0.55f else 0.35f),
                                colors.cardSurfaceElevated,
                                colors.bgTop
                            )
                        )
                    )
                    .border(
                        width = 1.8.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.cyanGlow,
                                colors.electricBlueBright,
                                colors.cyanSoft
                            )
                        ),
                        shape = CircleShape
                    )
                    .clickable(onClick = onMicClick)
                    .testTag("voice_mic_button")
                    .semantics { contentDescription = micCd },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = colors.cyanSoft,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}

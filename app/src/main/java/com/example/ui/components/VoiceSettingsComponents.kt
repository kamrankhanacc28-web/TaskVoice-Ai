package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.VoiceGenderPreference
import com.example.ui.theme.TaskVoiceTheme
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

@Composable
fun VoiceGenderOptionCard(
    gender: VoiceGenderPreference,
    isSelected: Boolean,
    isSupported: Boolean,
    isLanguageInstalled: Boolean,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onPreviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val effectiveAlpha = if (isSupported && isLanguageInstalled) 1f else 0.58f
    val activeGlow = isSelected && isSupported && isLanguageInstalled

    Box(
        modifier = modifier
            .clip(shape)
            .alpha(effectiveAlpha)
            .drawBehind {
                if (activeGlow) {
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.electricBlueBright.copy(alpha = 0.22f),
                                colors.violetAmbient.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = size.width * 0.85f
                        ),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    )
                }
            }
            .background(
                color = if (activeGlow) colors.cardSurfaceElevated else colors.cardSurface,
                shape = shape
            )
            .border(
                width = if (activeGlow) 1.6.dp else 1.dp,
                brush = if (activeGlow) {
                    Brush.linearGradient(
                        colors = listOf(colors.cyanGlow, colors.electricBlueBright)
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(colors.glassBorderLight, colors.glassBorderSubtle)
                    )
                },
                shape = shape
            )
            .clickable { onSelect() }
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("voice_card_${gender.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VoiceAvatarBadge(gender = gender)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = gender.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isLanguageInstalled || !isSupported) {
                        Text(
                            text = if (!isLanguageInstalled) "Language missing" else "Unavailable",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = colors.amberAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { onPreviewClick() }
                    .testTag("preview_${gender.name.lowercase()}_voice_button"),
                shape = RoundedCornerShape(50),
                color = if (isPreviewing) {
                    colors.electricBlueBright.copy(alpha = 0.22f)
                } else {
                    colors.rowSurface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isPreviewing) colors.cyanSoft else colors.glassBorderLight
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (isPreviewing) colors.cyanSoft else colors.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPreviewing) {
                            stringResource(R.string.preview_voice_speaking)
                        } else {
                            stringResource(R.string.voice_settings_preview_chip)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = if (isPreviewing) colors.cyanSoft else colors.textPrimary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceAvatarBadge(gender: VoiceGenderPreference) {
    val colors = TaskVoiceTheme.colors
    val backdropColor = if (gender == VoiceGenderPreference.MALE) {
        colors.electricBlue.copy(alpha = 0.28f)
    } else {
        colors.violetAmbient.copy(alpha = 0.28f)
    }
    val shirtColor = if (gender == VoiceGenderPreference.MALE) {
        colors.electricBlueBright
    } else {
        colors.violetAmbient
    }

    Canvas(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(backdropColor)
    ) {
        val w = size.width
        val h = size.height
        val skinColor = colors.pendingWarmCount
        val hairColor = colors.bgTop

        // Shoulders / shirt
        drawCircle(
            color = shirtColor,
            radius = w * 0.44f,
            center = Offset(w * 0.5f, h * 0.98f)
        )

        // Back hair for female avatar
        if (gender == VoiceGenderPreference.FEMALE) {
            drawCircle(
                color = hairColor,
                radius = w * 0.30f,
                center = Offset(w * 0.5f, h * 0.42f)
            )
            drawRoundRect(
                color = hairColor,
                topLeft = Offset(w * 0.22f, h * 0.38f),
                size = Size(w * 0.56f, h * 0.30f),
                cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
            )
        }

        // Face
        drawCircle(
            color = skinColor,
            radius = w * 0.21f,
            center = Offset(w * 0.5f, h * 0.43f)
        )

        // Top hair
        drawArc(
            color = hairColor,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(w * 0.27f, h * 0.19f),
            size = Size(w * 0.46f, h * 0.34f)
        )
    }
}

@Composable
fun VoicePreviewWaveform(
    isSpeaking: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val transition = rememberInfiniteTransition(label = "voice_settings_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val amplitudeMultiplier = if (isSpeaking) 1.0f else 0.58f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
    ) {
        val midY = size.height / 2f
        val width = size.width
        val maxAmp = size.height * 0.40f * amplitudeMultiplier

        // Center horizontal baseline glow
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    colors.cyanGlow.copy(alpha = 0.45f),
                    colors.violetAmbient.copy(alpha = 0.45f),
                    Color.Transparent
                )
            ),
            start = Offset(0f, midY),
            end = Offset(width, midY),
            strokeWidth = 1.6.dp.toPx()
        )

        val steps = 110
        val upperPath = Path()
        val lowerPath = Path()

        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val x = t * width
            val centerDistance = ((t - 0.5f) / 0.24f).toDouble()
            val envelope = exp(-centerDistance.pow(2.0)).toFloat()
            val carrier = sin(t * 5.2f * PI.toFloat() - phase) * 0.38f + 0.62f
            val yOffset = maxAmp * envelope * carrier

            if (i == 0) {
                upperPath.moveTo(x, midY - yOffset)
                lowerPath.moveTo(x, midY + yOffset)
            } else {
                upperPath.lineTo(x, midY - yOffset)
                lowerPath.lineTo(x, midY + yOffset)
            }
        }

        val waveBrush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                colors.cyanGlow,
                colors.electricBlueBright,
                colors.violetAmbient,
                Color.Transparent
            )
        )

        // Glow underlay
        drawPath(
            path = upperPath,
            brush = waveBrush,
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
            alpha = if (isSpeaking) 0.35f else 0.20f
        )
        drawPath(
            path = lowerPath,
            brush = waveBrush,
            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
            alpha = if (isSpeaking) 0.35f else 0.20f
        )

        // Crisp foreground waves
        drawPath(
            path = upperPath,
            brush = waveBrush,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = lowerPath,
            brush = waveBrush,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceGradientSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String,
    bottomLabels: List<String> = emptyList()
) {
    val colors = TaskVoiceTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = colors.cyanSoft,
                fontWeight = FontWeight.SemiBold
            )
        }

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            interactionSource = interactionSource,
            colors = SliderDefaults.colors(
                thumbColor = colors.electricBlueBright,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            ),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(colors.electricBlueBright)
                        .border(2.dp, colors.cyanSoft.copy(alpha = 0.65f), CircleShape)
                )
            },
            track = { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(colors.electricBlueBright, colors.violetAmbient)
                            )
                        )
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )

        if (bottomLabels.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                bottomLabels.forEach { caption ->
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

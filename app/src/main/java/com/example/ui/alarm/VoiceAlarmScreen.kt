package com.example.ui.alarm

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.reminder.ActiveAlarmSession
import com.example.ui.theme.TaskVoiceTheme
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun VoiceAlarmScreen(
    session: ActiveAlarmSession,
    onSnooze5Minutes: () -> Unit,
    onDismissAlarm: () -> Unit,
    onMarkCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "alarm_ring_pulse")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (session.isSpeaking) 900 else 2400,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "alarm_wave_phase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.bgTop,
                        colors.bgMiddle,
                        colors.bgTop
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Brand Header + Reminder Title & Time
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                AlarmDiamondLogo()

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.SemiBold)) {
                            append("TaskVoice ")
                        }
                        withStyle(SpanStyle(color = colors.electricBlueBright, fontWeight = FontWeight.Bold)) {
                            append("AI")
                        }
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.alarm_eyebrow_title),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = colors.electricBlueBright,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = session.scheduledTimeFormatted,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 48.sp,
                        lineHeight = 52.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = session.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = session.notes.ifBlank {
                        stringResource(R.string.alarm_default_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Centerpiece Concentric Glowing Rings + Waveform + Spoken Message
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f + 10.dp.toPx()
                    val outerRadius = 116.dp.toPx()
                    val midRadius = 96.dp.toPx()
                    val innerRadius = 78.dp.toPx()

                    // Soft radial backdrop glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.electricBlueBright.copy(alpha = 0.22f),
                                colors.violetAmbient.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = outerRadius * 1.45f
                        ),
                        radius = outerRadius * 1.45f,
                        center = Offset(cx, cy)
                    )

                    // Side glowing waveform bars radiating horizontally
                    val barCount = 11
                    val barWidth = 3.dp.toPx()
                    val barGap = 6.dp.toPx()
                    val maxHalfH = 38.dp.toPx()
                    val boost = if (session.isSpeaking) 1.0f else 0.65f

                    for (i in 0 until barCount) {
                        val xOffset = outerRadius + 4.dp.toPx() + i * barGap
                        if (cx - xOffset > 6.dp.toPx()) {
                            val decay = (1f - i.toFloat() / barCount).coerceIn(0.15f, 1f)
                            val pulse = 0.65f + 0.35f * sin(wavePhase + i * 0.65f)
                            val halfH = (maxHalfH * decay * pulse * boost).coerceAtLeast(3.dp.toPx())
                            val barColor = if (i % 2 == 0) colors.cyanGlow else colors.violetAmbient

                            drawRoundRect(
                                color = barColor.copy(alpha = decay * 0.85f),
                                topLeft = Offset(cx - xOffset - barWidth / 2f, cy - halfH),
                                size = Size(barWidth, halfH * 2f),
                                cornerRadius = CornerRadius(barWidth, barWidth)
                            )
                            drawRoundRect(
                                color = barColor.copy(alpha = decay * 0.85f),
                                topLeft = Offset(cx + xOffset - barWidth / 2f, cy - halfH),
                                size = Size(barWidth, halfH * 2f),
                                cornerRadius = CornerRadius(barWidth, barWidth)
                            )
                        }
                    }

                    // Concentric luminous rings
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                colors.cyanGlow.copy(alpha = 0.45f),
                                colors.violetAmbient.copy(alpha = 0.55f),
                                colors.electricBlueBright.copy(alpha = 0.65f),
                                colors.cyanGlow.copy(alpha = 0.45f)
                            ),
                            center = Offset(cx, cy)
                        ),
                        radius = outerRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.electricBlueBright.copy(alpha = 0.50f),
                                colors.violetAmbient.copy(alpha = 0.45f)
                            )
                        ),
                        radius = midRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.violetAmbient.copy(alpha = 0.70f),
                                colors.cyanGlow.copy(alpha = 0.55f)
                            )
                        ),
                        radius = innerRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                // Top Circular Mic Badge perched on top of the rings
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = 2.dp)
                        .size(50.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = colors.violetAmbient,
                            spotColor = colors.cyanGlow
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(colors.cardSurfaceElevated, colors.bgTop)
                            )
                        )
                        .border(
                            width = 1.8.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(colors.cyanGlow, colors.violetAmbient)
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = colors.cyanSoft,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Spoken Reminder Text centered inside the ring
                Text(
                    text = session.announcementText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                colors.purpleAccent,
                                colors.cyanSoft,
                                colors.purpleAccent
                            )
                        )
                    ),
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 210.dp)
                        .offset(y = 14.dp)
                        .testTag("alarm_announcement_text")
                )
            }

            // Bottom Action Controls: Snooze 5 Minutes, Dismiss Alarm, Mark as Completed
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .shadow(
                            elevation = 18.dp,
                            shape = RoundedCornerShape(50),
                            ambientColor = colors.electricBlueBright,
                            spotColor = colors.electricBlueBright
                        )
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(colors.electricBlueBright, colors.electricBlue)
                            )
                        )
                        .clickable(onClick = onSnooze5Minutes)
                        .testTag("alarm_snooze_button"),
                    contentAlignment = Alignment.Center
                ) {
                    val snoozeLabel = if (session.snoozeDurationMinutes == 1) {
                        "Snooze 1 Minute"
                    } else {
                        "Snooze ${session.snoozeDurationMinutes} Minutes"
                    }
                    Text(
                        text = snoozeLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onDismissAlarm)
                            .testTag("alarm_dismiss_button"),
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                        border = BorderStroke(
                            width = 1.4.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(colors.violetAmbient, colors.indigoAmbient)
                            )
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.alarm_dismiss_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onMarkCompleted)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("alarm_complete_button"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.cardSurfaceElevated)
                                .border(
                                    width = 1.6.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(colors.cyanSoft, colors.violetAmbient)
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.cyanSoft,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.alarm_mark_completed),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                lineHeight = 15.sp
                            ),
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmDiamondLogo() {
    val colors = TaskVoiceTheme.colors
    Box(
        modifier = Modifier.size(50.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .rotate(45f)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.cardSurfaceElevated, colors.bgTop)
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(colors.cyanGlow, colors.violetAmbient)
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
        )
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = stringResource(R.string.cd_app_logo),
            tint = colors.cyanSoft,
            modifier = Modifier.size(22.dp)
        )
    }
}

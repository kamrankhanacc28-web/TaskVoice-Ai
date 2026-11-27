package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.NextAlarmInfo
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun NextAlarmCard(
    nextAlarm: NextAlarmInfo?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                // Base atmospheric card gradient
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            colors.cardSurface,
                            colors.cardSurfaceElevated,
                            colors.indigoAmbient.copy(alpha = 0.55f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                // Soft purple-violet ambient glow behind the right orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.violetAmbient.copy(alpha = 0.24f),
                            colors.cyanGlow.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.80f, size.height * 0.52f),
                        radius = size.width * 0.45f
                    ),
                    radius = size.width * 0.45f,
                    center = Offset(size.width * 0.80f, size.height * 0.52f)
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.glassBorderLight,
                        colors.violetAmbient.copy(alpha = 0.30f),
                        colors.glassBorderSubtle
                    )
                ),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .testTag("next_alarm_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.next_alarm_label),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = nextAlarm?.timeFormatted ?: stringResource(R.string.no_upcoming_alarm_time),
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 31.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = nextAlarm?.title ?: stringResource(R.string.no_upcoming_alarm_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = nextAlarm?.countdownText ?: stringResource(R.string.no_upcoming_alarm_subtitle),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Translucent glowing glass orb ring matching reference
            Box(
                modifier = Modifier.size(86.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(86.dp)) {
                    val radius = size.minDimension / 2f - 4.dp.toPx()
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Inner soft sheen
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.textPrimary.copy(alpha = 0.08f),
                                colors.indigoAmbient.copy(alpha = 0.22f),
                                colors.violetAmbient.copy(alpha = 0.14f)
                            ),
                            center = Offset(center.x - radius * 0.2f, center.y - radius * 0.25f),
                            radius = radius * 1.2f
                        ),
                        radius = radius,
                        center = center
                    )

                    // Luminous rim stroke
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.textPrimary.copy(alpha = 0.55f),
                                colors.cyanSoft.copy(alpha = 0.30f),
                                colors.violetAmbient.copy(alpha = 0.50f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        ),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
    }
}

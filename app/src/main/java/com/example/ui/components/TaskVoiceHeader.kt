package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.TaskVoiceTheme

@Composable
fun TaskVoiceHeader(
    greeting: String,
    userName: String,
    formattedDate: String,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TaskVoiceLogoBadge()
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "$greeting, $userName",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val profileCd = stringResource(R.string.cd_profile_button)
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onProfileClick)
                    .testTag("profile_button")
                    .semantics { contentDescription = profileCd },
                shape = CircleShape,
                color = colors.profileCircleBg,
                border = BorderStroke(1.dp, colors.glassBorderLight)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val datePrefix = stringResource(R.string.today_date_prefix)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.textMuted, fontWeight = FontWeight.Normal)) {
                    append(datePrefix)
                }
                withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Medium)) {
                    append(formattedDate)
                }
            },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
        )
    }
}

@Composable
fun TaskVoiceLogoBadge(modifier: Modifier = Modifier) {
    val colors = TaskVoiceTheme.colors
    val logoCd = stringResource(R.string.cd_app_logo)

    Box(
        modifier = modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.cardSurfaceElevated, colors.bgTop)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.cyanGlow.copy(alpha = 0.45f),
                        colors.violetAmbient.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(12.dp)
            )
            .semantics { contentDescription = logoCd },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(34.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Ambient cyan-violet halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.cyanGlow.copy(alpha = 0.28f),
                        colors.violetAmbient.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(cx, cy)
            )

            // Side waveform bars
            val barHeights = listOf(0.22f, 0.44f, 0.30f)
            val offsets = listOf(0.38f, 0.27f, 0.18f)
            val barWidth = size.width * 0.055f

            barHeights.forEachIndexed { idx, hRatio ->
                val xOffset = size.width * offsets[idx]
                val barH = size.height * hRatio
                val topY = cy - barH / 2f
                val barColor = if (idx == 1) colors.cyanGlow else colors.electricBlueBright
                // Left bar
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(cx - xOffset - barWidth / 2f, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth, barWidth)
                )
                // Right bar
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(cx + xOffset - barWidth / 2f, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth, barWidth)
                )
            }

            // Center microphone capsule
            val micW = size.width * 0.22f
            val micH = size.height * 0.36f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.cyanGlow, colors.violetAmbient)
                ),
                topLeft = Offset(cx - micW / 2f, cy - micH * 0.62f),
                size = Size(micW, micH),
                cornerRadius = CornerRadius(micW / 2f, micW / 2f)
            )

            // Microphone cradle arc & stand
            val arcRadius = micW * 0.85f
            drawArc(
                color = colors.cyanSoft,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - arcRadius, cy - arcRadius * 0.35f),
                size = Size(arcRadius * 2f, arcRadius * 1.4f),
                style = Stroke(width = size.width * 0.055f, cap = StrokeCap.Round)
            )
            drawLine(
                color = colors.cyanSoft,
                start = Offset(cx, cy + arcRadius * 1.05f),
                end = Offset(cx, cy + arcRadius * 1.45f),
                strokeWidth = size.width * 0.055f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = colors.cyanSoft,
                start = Offset(cx - micW * 0.55f, cy + arcRadius * 1.45f),
                end = Offset(cx + micW * 0.55f, cy + arcRadius * 1.45f),
                strokeWidth = size.width * 0.055f,
                cap = StrokeCap.Round
            )
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.TaskLanguage
import com.example.domain.model.VoiceConfirmationState
import com.example.domain.usecase.DateTimeHelper
import com.example.ui.theme.TaskVoiceTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun VoiceAssistantOrb(
    isListening: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "assistant_orb")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 1100 else 3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )

    Box(
        modifier = modifier.size(72.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(72.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.cyanGlow.copy(alpha = if (isListening) 0.36f else 0.22f),
                        colors.violetAmbient.copy(alpha = 0.22f),
                        colors.cardSurfaceElevated.copy(alpha = 0.90f)
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(colors.cyanGlow.copy(alpha = 0.7f), colors.violetAmbient.copy(alpha = 0.7f))
                ),
                radius = radius - 1.5.dp.toPx(),
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Inner glowing wave ribbon
            val wavePath = Path()
            val innerR = radius * 0.68f
            val steps = 28
            for (i in 0..steps) {
                val t = i.toFloat() / steps.toFloat()
                val x = center.x - innerR + t * (innerR * 2f)
                val envelope = sin(t * PI).toFloat()
                val amp = radius * (if (isListening) 0.28f else 0.18f) * envelope
                val y = center.y + sin(phase + t * 6.5f) * amp
                if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
            }
            drawPath(
                path = wavePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(colors.cyanGlow, Color.White, colors.violetAmbient)
                ),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun VoiceHeroMicrophone(
    isListening: Boolean,
    rmsNormalized: Float,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val smoothedRms by animateFloatAsState(
        targetValue = if (isListening) rmsNormalized.coerceIn(0.20f, 1.0f) else 0.22f,
        animationSpec = tween(durationMillis = 140),
        label = "rms_amp"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "hero_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 850 else 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hero_wave_phase"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(114.dp)
        ) {
            val centerY = size.height / 2f
            val centerX = size.width / 2f
            val micOuterRadius = 52.dp.toPx()

            // Horizontal ambient glow
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colors.electricBlueBright.copy(alpha = if (isListening) 0.22f else 0.12f),
                        colors.violetAmbient.copy(alpha = if (isListening) 0.24f else 0.14f),
                        Color.Transparent
                    )
                ),
                topLeft = Offset(0f, centerY - 26.dp.toPx()),
                size = Size(size.width, 52.dp.toPx())
            )

            // Center glowing baseline
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colors.cyanGlow.copy(alpha = 0.65f),
                        colors.violetAmbient.copy(alpha = 0.65f),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = 1.6.dp.toPx()
            )

            val weights = floatArrayOf(
                0.86f, 0.56f, 0.96f, 0.72f, 0.44f, 0.84f, 0.60f, 0.36f,
                0.52f, 0.30f, 0.40f, 0.22f, 0.28f, 0.16f
            )
            val barSpacing = 6.dp.toPx()
            val barWidth = 2.8.dp.toPx()
            val maxHalfH = size.height * 0.44f
            val amplitudeScale = if (isListening) (0.55f + smoothedRms * 0.65f) else 0.55f

            weights.forEachIndexed { idx, baseWeight ->
                val xDist = micOuterRadius + 8.dp.toPx() + idx * barSpacing
                if (centerX - xDist > 8.dp.toPx()) {
                    val pulse = 0.78f + 0.22f * sin(wavePhase + idx * 0.6f)
                    val halfH = (baseWeight * maxHalfH * pulse * amplitudeScale)
                        .coerceAtLeast(3.dp.toPx())
                    val alpha = (1f - idx.toFloat() / weights.size * 0.50f).coerceIn(0.28f, 1f)

                    val leftBrush = Brush.verticalGradient(
                        colors = listOf(
                            colors.cyanGlow.copy(alpha = alpha * 0.45f),
                            colors.cyanGlow.copy(alpha = alpha),
                            colors.electricBlueBright.copy(alpha = alpha),
                            colors.cyanGlow.copy(alpha = alpha * 0.45f)
                        ),
                        startY = centerY - halfH,
                        endY = centerY + halfH
                    )
                    val rightBrush = Brush.verticalGradient(
                        colors = listOf(
                            colors.violetAmbient.copy(alpha = alpha * 0.45f),
                            colors.purpleAccent.copy(alpha = alpha),
                            colors.violetAmbient.copy(alpha = alpha),
                            colors.violetAmbient.copy(alpha = alpha * 0.45f)
                        ),
                        startY = centerY - halfH,
                        endY = centerY + halfH
                    )

                    drawRoundRect(
                        brush = leftBrush,
                        topLeft = Offset(centerX - xDist - barWidth / 2f, centerY - halfH),
                        size = Size(barWidth, halfH * 2f),
                        cornerRadius = CornerRadius(barWidth, barWidth)
                    )
                    drawRoundRect(
                        brush = rightBrush,
                        topLeft = Offset(centerX + xDist - barWidth / 2f, centerY - halfH),
                        size = Size(barWidth, halfH * 2f),
                        cornerRadius = CornerRadius(barWidth, barWidth)
                    )
                }
            }
        }

        val micCd = stringResource(R.string.cd_voice_mic_button)
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(94.dp)
                .shadow(
                    elevation = if (isListening) 24.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = colors.cyanGlow,
                    spotColor = colors.violetAmbient
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.cyanGlow, colors.electricBlueBright, colors.violetAmbient)
                    )
                )
                .padding(3.5.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            colors.violetAmbient.copy(alpha = if (isListening) 0.72f else 0.46f),
                            colors.electricBlue.copy(alpha = 0.65f),
                            colors.cardSurfaceElevated
                        )
                    )
                )
                .clickable(onClick = onMicClick)
                .testTag("voice_assistant_main_mic")
                .semantics { contentDescription = micCd },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceExampleCommandChips(
    onChipSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val examples = listOf(
        "Create a Task" to "Remind me tomorrow at 8 AM to study Accounting",
        "Set a Reminder" to "Remind me today at 6 PM to review notes",
        "Show My Schedule" to "Show today's schedule",
        "Start Focus Timer" to "Start focus timer",
        "Today's Progress" to "Show today's progress",
        "Suggest Reschedule" to "Suggest a new time for Study Accounting"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.voice_example_commands_title),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            examples.forEach { (label, commandText) ->
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { onChipSelected(commandText) }
                        .testTag("voice_example_${label.lowercase().replace(" ", "_").replace("'", "")}"),
                    shape = RoundedCornerShape(50),
                    color = colors.rowSurface,
                    border = BorderStroke(1.dp, colors.glassBorderLight)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceSpeechAndConfirmationCard(
    transcript: String,
    statusMessage: String?,
    confirmation: VoiceConfirmationState?,
    use24HourFormat: Boolean,
    onEditTranscript: () -> Unit,
    onConfirm: () -> Unit,
    onEditConfirmation: () -> Unit,
    onDismissConfirmation: () -> Unit,
    onSelectCompleteCandidate: (Long) -> Unit,
    onSelectRescheduleCandidate: (Long) -> Unit,
    onApplySuggestion: (String) -> Unit,
    onRetryPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onAllowSystemFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.voice_recognized_section_title),
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
            color = colors.textPrimary,
            fontWeight = FontWeight.Medium
        )

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_recognized_card"),
            shape = RoundedCornerShape(18.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.glassBorderLight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.voice_what_i_heard),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                    IconButton(
                        onClick = onEditTranscript,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("edit_transcript_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_transcript),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = transcript.ifBlank {
                        statusMessage ?: "Tap the microphone or pick an example command above to begin."
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                    color = if (transcript.isBlank()) colors.textMuted else colors.textPrimary
                )

                if (confirmation != null) {
                    HorizontalDivider(color = colors.glassBorderSubtle)

                    ConfirmationContentBody(
                        confirmation = confirmation,
                        statusMessage = statusMessage,
                        use24HourFormat = use24HourFormat,
                        onConfirm = onConfirm,
                        onEdit = onEditConfirmation,
                        onDismiss = onDismissConfirmation,
                        onSelectCompleteCandidate = onSelectCompleteCandidate,
                        onSelectRescheduleCandidate = onSelectRescheduleCandidate,
                        onApplySuggestion = onApplySuggestion,
                        onRetryPermission = onRetryPermission,
                        onOpenAppSettings = onOpenAppSettings,
                        onAllowSystemFallback = onAllowSystemFallback
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfirmationContentBody(
    confirmation: VoiceConfirmationState,
    statusMessage: String?,
    use24HourFormat: Boolean,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    onSelectCompleteCandidate: (Long) -> Unit,
    onSelectRescheduleCandidate: (Long) -> Unit,
    onApplySuggestion: (String) -> Unit,
    onRetryPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onAllowSystemFallback: () -> Unit
) {
    val colors = TaskVoiceTheme.colors

    when (confirmation) {
        is VoiceConfirmationState.CreateTask -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.voice_command_confirmation),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Text(
                    text = confirmation.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${DateTimeHelper.formatEpochDay(confirmation.scheduledDateEpochDay)}, " +
                        DateTimeHelper.formatTime(confirmation.hour, confirmation.minute, use24HourFormat),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.cyanSoft
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetaTagChip(text = confirmation.category.label)
                    MetaTagChip(text = confirmation.language.label)
                    if (confirmation.hasAlarm) MetaTagChip(text = "Alarm On")
                }
                if (confirmation.existingDuplicateTaskId != null || statusMessage != null) {
                    Text(
                        text = statusMessage ?: "Matching task exists; confirming updates it cleanly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.amberAccent
                    )
                }
                ConfirmEditButtonsRow(
                    confirmLabel = stringResource(R.string.voice_confirm_button),
                    editLabel = stringResource(R.string.voice_edit_button),
                    onConfirm = onConfirm,
                    onEdit = onEdit
                )
            }
        }

        is VoiceConfirmationState.CompleteTask -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.voice_command_confirmation),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Text(
                    text = if (confirmation.matchingTasks.size > 1) {
                        "Multiple tasks match. Select the task to mark completed:"
                    } else {
                        "Mark this task as completed?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                confirmation.matchingTasks.take(5).forEach { task ->
                    val isSelected = task.id == confirmation.selectedTaskId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectCompleteCandidate(task.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.electricBlueBright.copy(alpha = 0.16f) else colors.rowSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.electricBlueBright else colors.glassBorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSelected) colors.cyanSoft else colors.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = DateTimeHelper.formatTime(task.hour, task.minute, use24HourFormat),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
                ConfirmEditButtonsRow(
                    confirmLabel = "Mark Completed",
                    editLabel = "Cancel",
                    confirmEnabled = confirmation.selectedTaskId != null,
                    onConfirm = onConfirm,
                    onEdit = onDismiss
                )
            }
        }

        is VoiceConfirmationState.RescheduleTask -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reschedule Confirmation",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                if (confirmation.matchingTasks.size > 1) {
                    Text(
                        text = "Select which task to reschedule:",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                confirmation.matchingTasks.take(4).forEach { task ->
                    val isSelected = task.id == confirmation.selectedTaskId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectRescheduleCandidate(task.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colors.electricBlueBright.copy(alpha = 0.16f) else colors.rowSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.electricBlueBright else colors.glassBorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = DateTimeHelper.formatTime(task.hour, task.minute, use24HourFormat),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
                Text(
                    text = "New Time: ${DateTimeHelper.formatEpochDay(confirmation.suggestedEpochDay)} at " +
                        DateTimeHelper.formatTime(
                            confirmation.suggestedHour,
                            confirmation.suggestedMinute,
                            use24HourFormat
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.cyanSoft,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = confirmation.suggestionReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                ConfirmEditButtonsRow(
                    confirmLabel = stringResource(R.string.voice_confirm_button),
                    editLabel = stringResource(R.string.voice_edit_button),
                    confirmEnabled = confirmation.selectedTaskId != null,
                    onConfirm = onConfirm,
                    onEdit = onEdit
                )
            }
        }

        is VoiceConfirmationState.StartFocusTimer -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.voice_command_confirmation),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Text(
                    text = "${confirmation.label} • ${confirmation.durationMinutes} Minutes",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                ConfirmEditButtonsRow(
                    confirmLabel = "Start Timer",
                    editLabel = "Cancel",
                    onConfirm = onConfirm,
                    onEdit = onDismiss
                )
            }
        }

        is VoiceConfirmationState.ScheduleOverview -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${confirmation.title} (${confirmation.tasks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.cyanSoft,
                    fontWeight = FontWeight.SemiBold
                )
                if (confirmation.tasks.isEmpty()) {
                    Text(
                        text = "No tasks scheduled for this period.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    confirmation.tasks.take(5).forEach { task ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = DateTimeHelper.formatTime(task.hour, task.minute, use24HourFormat),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
                ConfirmEditButtonsRow(
                    confirmLabel = "Open Schedule",
                    editLabel = "Dismiss",
                    onConfirm = onConfirm,
                    onEdit = onDismiss
                )
            }
        }

        is VoiceConfirmationState.TaskStatusOverview -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${confirmation.title} (${confirmation.tasks.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.cyanSoft,
                    fontWeight = FontWeight.SemiBold
                )
                if (confirmation.tasks.isEmpty()) {
                    Text(
                        text = if (confirmation.showCompleted) "No completed tasks yet." else "All tasks are completed!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    confirmation.tasks.take(5).forEach { task ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = DateTimeHelper.formatTime(task.hour, task.minute, use24HourFormat),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (confirmation.showCompleted) colors.emeraldAccent else colors.amberAccent
                            )
                        }
                    }
                }
                ConfirmEditButtonsRow(
                    confirmLabel = if (confirmation.showCompleted) "Open History" else "Open Schedule",
                    editLabel = "Dismiss",
                    onConfirm = onConfirm,
                    onEdit = onDismiss
                )
            }
        }

        is VoiceConfirmationState.ProductivityOverview -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = confirmation.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.cyanSoft,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = confirmation.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                LinearProgressIndicator(
                    progress = { (confirmation.percentage / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = colors.electricBlueBright,
                    trackColor = colors.progressTrack
                )
                Text(
                    text = "${confirmation.percentage}% Complete",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                ConfirmEditButtonsRow(
                    confirmLabel = "Open Details",
                    editLabel = "Dismiss",
                    onConfirm = onConfirm,
                    onEdit = onDismiss
                )
            }
        }

        is VoiceConfirmationState.AmbiguousCommand -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.amberAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Clarification Needed",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.amberAccent
                    )
                }
                Text(
                    text = confirmation.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    confirmation.suggestions.forEach { suggestion ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onApplySuggestion(suggestion) },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.rowSurface,
                            border = BorderStroke(1.dp, colors.glassBorderLight)
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.cyanSoft,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        is VoiceConfirmationState.ErrorFeedback -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.roseAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = confirmation.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.roseAccent
                    )
                }
                Text(
                    text = confirmation.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (confirmation.canRetryPermission) {
                        OutlinedButton(
                            onClick = onRetryPermission,
                            border = BorderStroke(1.dp, colors.cyanSoft)
                        ) {
                            Text("Grant Mic", color = colors.cyanSoft)
                        }
                    }
                    if (confirmation.canOpenAppSettings) {
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            border = BorderStroke(1.dp, colors.glassBorderLight)
                        ) {
                            Text("Open Settings", color = colors.textPrimary)
                        }
                    }
                    if (confirmation.canAllowSystemFallback) {
                        OutlinedButton(
                            onClick = onAllowSystemFallback,
                            border = BorderStroke(1.dp, colors.cyanSoft)
                        ) {
                            Text("Use System Speech", color = colors.cyanSoft)
                        }
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Dismiss", color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaTagChip(text: String) {
    val colors = TaskVoiceTheme.colors
    Surface(
        shape = RoundedCornerShape(50),
        color = colors.rowSurface,
        border = BorderStroke(1.dp, colors.glassBorderSubtle)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ConfirmEditButtonsRow(
    confirmLabel: String,
    editLabel: String,
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = TaskVoiceTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (confirmEnabled) {
                        Brush.horizontalGradient(
                            colors = listOf(colors.electricBlueBright, colors.violetAmbient)
                        )
                    } else {
                        Brush.horizontalGradient(
                            colors = listOf(colors.progressTrack, colors.progressTrack)
                        )
                    }
                )
                .clickable(enabled = confirmEnabled, onClick = onConfirm)
                .testTag("voice_confirm_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = confirmLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = if (confirmEnabled) Color.White else colors.textMuted,
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedButton(
            onClick = onEdit,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, colors.glassBorderLight),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.rowSurface,
                contentColor = colors.textPrimary
            ),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("voice_edit_button")
        ) {
            Text(
                text = editLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun VoiceFocusTimerCard(
    label: String,
    remainingSeconds: Int,
    totalSeconds: Int,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onReset: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val progress = if (totalSeconds <= 0) 0f else (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_focus_timer_card"),
        shape = RoundedCornerShape(18.dp),
        color = colors.cardSurfaceElevated,
        border = BorderStroke(1.dp, colors.cyanSoft.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = colors.cyanSoft
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    color = colors.cyanSoft,
                    fontWeight = FontWeight.Bold
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = colors.electricBlueBright,
                trackColor = colors.progressTrack
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onTogglePause) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "Resume timer" else "Pause timer",
                        tint = colors.textPrimary
                    )
                }
                IconButton(onClick = onReset) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset timer",
                        tint = colors.textSecondary
                    )
                }
                IconButton(onClick = onStop) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop timer",
                        tint = colors.roseAccent
                    )
                }
            }
        }
    }
}

@Composable
fun VoiceLanguageAndControlsBar(
    selectedLanguage: TaskLanguage,
    showKeyboardInput: Boolean,
    showRecentCommands: Boolean,
    recentCount: Int,
    onSelectLanguage: (TaskLanguage) -> Unit,
    onToggleKeyboardInput: () -> Unit,
    onToggleRecentCommands: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val languages = listOf(TaskLanguage.ENGLISH, TaskLanguage.URDU)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Segmented English / Urdu toggle matching reference
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.rowSurface,
            border = BorderStroke(1.dp, colors.glassBorderLight)
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                languages.forEach { lang ->
                    val selected = lang == selectedLanguage
                    val bgColor = when {
                        selected && colors.isDark -> Color.White
                        selected && !colors.isDark -> colors.electricBlueBright
                        else -> Color.Transparent
                    }
                    val textColor = when {
                        selected && colors.isDark -> Color(0xFF0A0F1E)
                        selected && !colors.isDark -> Color.White
                        else -> colors.textSecondary
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(11.dp))
                            .background(bgColor)
                            .clickable { onSelectLanguage(lang) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("voice_lang_${lang.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lang.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                            color = textColor,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleKeyboardInput)
                    .testTag("voice_keyboard_toggle"),
                shape = RoundedCornerShape(12.dp),
                color = if (showKeyboardInput) colors.electricBlueBright.copy(alpha = 0.22f) else colors.rowSurface,
                border = BorderStroke(
                    1.dp,
                    if (showKeyboardInput) colors.cyanSoft else colors.glassBorderLight
                )
            ) {
                Box(
                    modifier = Modifier.padding(11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = stringResource(R.string.cd_toggle_keyboard_input),
                        tint = if (showKeyboardInput) colors.cyanSoft else colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleRecentCommands)
                    .testTag("voice_recent_toggle"),
                shape = RoundedCornerShape(12.dp),
                color = if (showRecentCommands) colors.electricBlueBright.copy(alpha = 0.22f) else colors.rowSurface,
                border = BorderStroke(
                    1.dp,
                    if (showRecentCommands) colors.cyanSoft else colors.glassBorderLight
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.cd_toggle_recent_commands),
                        tint = if (showRecentCommands) colors.cyanSoft else colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    if (recentCount > 0) {
                        Text(
                            text = recentCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.cyanSoft,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

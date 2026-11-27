package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.TaskLanguage
import com.example.data.local.UserPreferences
import com.example.data.local.VoiceGenderPreference
import com.example.data.reminder.TtsCatalogController
import com.example.data.reminder.TtsCatalogSnapshot
import com.example.data.reminder.VoiceGenderClassifier
import com.example.domain.usecase.AlarmMessageFormatter
import com.example.ui.components.VoiceGenderOptionCard
import com.example.ui.components.VoiceGradientSliderRow
import com.example.ui.components.VoicePreviewWaveform
import com.example.ui.theme.TaskVoiceTheme
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun VoiceSettingsScreen(
    userPreferences: UserPreferences,
    onSaveVoiceSettings: (
        enginePackage: String,
        language: TaskLanguage,
        voiceGender: VoiceGenderPreference,
        voiceName: String,
        speed: Float,
        pitch: Float,
        volume: Float,
        autoAnnouncement: Boolean,
        repeatAnnouncement: Boolean
    ) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TaskVoiceTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedEnginePackage by remember(userPreferences.ttsEnginePackage) {
        mutableStateOf(userPreferences.ttsEnginePackage)
    }
    var selectedLanguage by remember(userPreferences.preferredLanguage) {
        mutableStateOf(userPreferences.preferredLanguage)
    }
    var selectedGender by remember(userPreferences.preferredVoiceGender) {
        mutableStateOf(userPreferences.preferredVoiceGender)
    }
    var selectedVoiceName by remember(userPreferences.preferredVoiceName) {
        mutableStateOf(userPreferences.preferredVoiceName)
    }
    var speechSpeed by remember(userPreferences.speechSpeed) {
        mutableFloatStateOf(userPreferences.speechSpeed)
    }
    var speechPitch by remember(userPreferences.speechPitch) {
        mutableFloatStateOf(userPreferences.speechPitch)
    }
    var speechVolume by remember(userPreferences.speechVolume) {
        mutableFloatStateOf(userPreferences.speechVolume)
    }
    var autoAnnouncement by remember(userPreferences.autoVoiceAnnouncement) {
        mutableStateOf(userPreferences.autoVoiceAnnouncement)
    }
    var repeatAnnouncement by remember(userPreferences.repeatAnnouncement) {
        mutableStateOf(userPreferences.repeatAnnouncement)
    }

    var catalog by remember { mutableStateOf(TtsCatalogSnapshot()) }
    var isSpeaking by remember { mutableStateOf(false) }
    var previewingGender by remember { mutableStateOf<VoiceGenderPreference?>(null) }
    var ttsFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var showEngineDropdown by remember { mutableStateOf(false) }
    var showVoiceListDropdown by remember { mutableStateOf(false) }

    val catalogController = remember(context) { TtsCatalogController(context) }
    DisposableEffect(catalogController) {
        onDispose { catalogController.shutdown() }
    }

    LaunchedEffect(selectedEnginePackage) {
        catalogController.loadCatalog(selectedEnginePackage) { snapshot ->
            scope.launch {
                catalog = snapshot
                val langAvailability = snapshot.languageAvailability[selectedLanguage]
                if (selectedVoiceName.isNotBlank() &&
                    langAvailability?.availableVoices?.none { it.name == selectedVoiceName } == true
                ) {
                    selectedVoiceName = VoiceGenderClassifier.resolveBestVoiceForPreferences(
                        availability = langAvailability,
                        preferredGender = selectedGender,
                        preferredVoiceName = ""
                    )?.name.orEmpty()
                }
            }
        }
    }

    val selectedAvailability = catalog.languageAvailability[selectedLanguage]
    val samplePhrase = remember(selectedLanguage) {
        AlarmMessageFormatter.samplePhrase(selectedLanguage)
    }

    fun openDeviceTtsSettings() {
        runCatching {
            val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            ttsFeedbackMessage = "Open Android Settings > Accessibility > Text-to-speech output to install voices."
        }
    }

    fun triggerPreview(
        targetGender: VoiceGenderPreference?,
        explicitVoiceName: String? = null
    ) {
        if (catalog.engineError != null) {
            ttsFeedbackMessage = catalog.engineError
            return
        }
        val availability = selectedAvailability
        if (availability == null || !availability.isLanguageInstalled) {
            ttsFeedbackMessage = availability?.statusMessage
                ?: "${selectedLanguage.label} voice is not installed on this device."
            return
        }

        if (targetGender != null) {
            val genderVoice = when (targetGender) {
                VoiceGenderPreference.MALE -> availability.maleVoice
                VoiceGenderPreference.FEMALE -> availability.femaleVoice
            }
            if (genderVoice == null) {
                ttsFeedbackMessage = "${targetGender.label} is not available for ${selectedLanguage.label} on ${catalog.activeEngineLabel.ifBlank { "this TTS engine" }}."
                return
            }
        }

        val resolvedVoiceName = explicitVoiceName ?: when (targetGender) {
            VoiceGenderPreference.MALE -> availability.maleVoice?.name
            VoiceGenderPreference.FEMALE -> availability.femaleVoice?.name
            null -> VoiceGenderClassifier.resolveBestVoiceForPreferences(
                availability = availability,
                preferredGender = selectedGender,
                preferredVoiceName = selectedVoiceName
            )?.name
        }

        ttsFeedbackMessage = null
        previewingGender = targetGender
        catalogController.speakPreview(
            language = selectedLanguage,
            voiceName = resolvedVoiceName,
            speed = speechSpeed,
            pitch = speechPitch,
            volume = speechVolume,
            sampleText = samplePhrase,
            onSpeakingChanged = { speaking ->
                scope.launch {
                    isSpeaking = speaking
                    if (!speaking) previewingGender = null
                }
            },
            onError = { err ->
                scope.launch {
                    isSpeaking = false
                    previewingGender = null
                    ttsFeedbackMessage = err
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.bgTop, colors.bgMiddle, colors.bgBottom)
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Top Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                IconButton(
                    onClick = {
                        catalogController.stopSpeaking()
                        onNavigateBack()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .testTag("voice_settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = colors.textPrimary
                    )
                }

                Text(
                    text = stringResource(R.string.voice_settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Active TTS Engine Picker (dynamic from device)
                if (catalog.engines.isNotEmpty() || catalog.engineError != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = catalog.engines.isNotEmpty()) {
                                    showEngineDropdown = true
                                }
                                .testTag("tts_engine_selector"),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(
                                1.dp,
                                if (catalog.engineError != null) colors.roseAccent else colors.glassBorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = colors.cyanSoft,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "TTS Engine",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                        Text(
                                            text = catalog.engineError
                                                ?: catalog.activeEngineLabel.ifBlank { "Loading TTS engines…" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (catalog.engineError != null) colors.roseAccent else colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (catalog.engines.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Select TTS engine",
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                        }

                        DropdownMenu(
                            expanded = showEngineDropdown,
                            onDismissRequest = { showEngineDropdown = false },
                            containerColor = colors.cardSurfaceElevated
                        ) {
                            catalog.engines.forEach { engineItem ->
                                val isCurrent = engineItem.packageName == catalog.activeEnginePackage
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = engineItem.label,
                                            color = if (isCurrent) colors.cyanSoft else colors.textPrimary,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        showEngineDropdown = false
                                        catalogController.stopSpeaking()
                                        isSpeaking = false
                                        previewingGender = null
                                        ttsFeedbackMessage = null
                                        selectedEnginePackage = engineItem.packageName
                                        selectedVoiceName = ""
                                    }
                                )
                            }
                        }
                    }
                }

                // 1. Language Selection Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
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
                        Text(
                            text = stringResource(R.string.voice_settings_language_section),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TaskLanguage.entries.forEach { lang ->
                                val isSelected = lang == selectedLanguage
                                val langAvail = catalog.languageAvailability[lang]
                                val installed = !catalog.isLoaded || langAvail?.isLanguageInstalled == true

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            catalogController.stopSpeaking()
                                            isSpeaking = false
                                            previewingGender = null
                                            ttsFeedbackMessage = null
                                            selectedLanguage = lang
                                            selectedVoiceName = VoiceGenderClassifier
                                                .resolveBestVoiceForPreferences(
                                                    availability = catalog.languageAvailability[lang],
                                                    preferredGender = selectedGender,
                                                    preferredVoiceName = ""
                                                )
                                                ?.name
                                                .orEmpty()
                                        }
                                        .testTag("voice_lang_${lang.name.lowercase()}"),
                                    shape = RoundedCornerShape(50),
                                    color = when {
                                        isSelected -> colors.electricBlueBright.copy(alpha = 0.16f)
                                        else -> colors.rowSurface
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = when {
                                            isSelected && !installed -> colors.amberAccent
                                            isSelected -> colors.electricBlueBright
                                            else -> colors.glassBorderLight
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (catalog.isLoaded && !installed) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.amberAccent)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = lang.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                            color = when {
                                                isSelected && installed -> colors.cyanSoft
                                                isSelected -> colors.amberAccent
                                                installed -> colors.textSecondary
                                                else -> colors.textMuted
                                            },
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Honest availability notice when language or gender voice is unavailable
                        if (catalog.isLoaded && selectedAvailability?.statusMessage != null) {
                            val isMissingLanguage = !selectedAvailability.isLanguageInstalled
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_availability_banner"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isMissingLanguage) {
                                    colors.roseBadgeBg
                                } else {
                                    colors.amberBadgeBg
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isMissingLanguage) {
                                        colors.roseAccent.copy(alpha = 0.55f)
                                    } else {
                                        colors.amberAccent.copy(alpha = 0.45f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (isMissingLanguage) colors.roseAccent else colors.amberAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedAvailability.statusMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textPrimary
                                        )
                                        if (isMissingLanguage) {
                                            TextButton(
                                                onClick = ::openDeviceTtsSettings,
                                                modifier = Modifier.padding(top = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Settings,
                                                    contentDescription = null,
                                                    tint = colors.cyanSoft,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Open Device TTS Settings",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = colors.cyanSoft
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Voice Selection (Male / Female)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.voice_settings_voice_section),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        val installedVoices = selectedAvailability?.availableVoices.orEmpty()
                        if (installedVoices.size > 1) {
                            Box {
                                TextButton(
                                    onClick = { showVoiceListDropdown = true },
                                    modifier = Modifier.testTag("installed_voice_picker_button")
                                ) {
                                    Text(
                                        text = "${installedVoices.size} voices",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.cyanSoft
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Choose installed voice profile",
                                        tint = colors.cyanSoft,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showVoiceListDropdown,
                                    onDismissRequest = { showVoiceListDropdown = false },
                                    containerColor = colors.cardSurfaceElevated
                                ) {
                                    installedVoices.forEach { voice ->
                                        val genderLabel = VoiceGenderClassifier.classifyGender(voice)?.label
                                        val display = if (genderLabel != null) {
                                            "${voice.name} ($genderLabel)"
                                        } else {
                                            voice.name
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = display,
                                                    color = if (voice.name == selectedVoiceName) {
                                                        colors.cyanSoft
                                                    } else {
                                                        colors.textPrimary
                                                    }
                                                )
                                            },
                                            onClick = {
                                                showVoiceListDropdown = false
                                                selectedVoiceName = voice.name
                                                VoiceGenderClassifier.classifyGender(voice)?.let {
                                                    selectedGender = it
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val languageInstalled = !catalog.isLoaded || selectedAvailability?.isLanguageInstalled == true
                    val supportsMale = !catalog.isLoaded || selectedAvailability?.supportsMale == true
                    val supportsFemale = !catalog.isLoaded || selectedAvailability?.supportsFemale == true

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoiceGenderOptionCard(
                            gender = VoiceGenderPreference.MALE,
                            isSelected = selectedGender == VoiceGenderPreference.MALE,
                            isSupported = supportsMale,
                            isLanguageInstalled = languageInstalled,
                            isPreviewing = isSpeaking && previewingGender == VoiceGenderPreference.MALE,
                            onSelect = {
                                ttsFeedbackMessage = null
                                if (!languageInstalled) {
                                    ttsFeedbackMessage = selectedAvailability?.statusMessage
                                } else if (!supportsMale) {
                                    ttsFeedbackMessage = "Male voice is not available for ${selectedLanguage.label} on this TTS engine."
                                } else {
                                    selectedGender = VoiceGenderPreference.MALE
                                    selectedVoiceName = selectedAvailability?.maleVoice?.name.orEmpty()
                                }
                            },
                            onPreviewClick = {
                                if (isSpeaking && previewingGender == VoiceGenderPreference.MALE) {
                                    catalogController.stopSpeaking()
                                    isSpeaking = false
                                    previewingGender = null
                                } else {
                                    if (supportsMale && languageInstalled) {
                                        selectedGender = VoiceGenderPreference.MALE
                                        selectedVoiceName = selectedAvailability?.maleVoice?.name.orEmpty()
                                    }
                                    triggerPreview(VoiceGenderPreference.MALE)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )

                        VoiceGenderOptionCard(
                            gender = VoiceGenderPreference.FEMALE,
                            isSelected = selectedGender == VoiceGenderPreference.FEMALE,
                            isSupported = supportsFemale,
                            isLanguageInstalled = languageInstalled,
                            isPreviewing = isSpeaking && previewingGender == VoiceGenderPreference.FEMALE,
                            onSelect = {
                                ttsFeedbackMessage = null
                                if (!languageInstalled) {
                                    ttsFeedbackMessage = selectedAvailability?.statusMessage
                                } else if (!supportsFemale) {
                                    ttsFeedbackMessage = "Female voice is not available for ${selectedLanguage.label} on this TTS engine."
                                } else {
                                    selectedGender = VoiceGenderPreference.FEMALE
                                    selectedVoiceName = selectedAvailability?.femaleVoice?.name.orEmpty()
                                }
                            },
                            onPreviewClick = {
                                if (isSpeaking && previewingGender == VoiceGenderPreference.FEMALE) {
                                    catalogController.stopSpeaking()
                                    isSpeaking = false
                                    previewingGender = null
                                } else {
                                    if (supportsFemale && languageInstalled) {
                                        selectedGender = VoiceGenderPreference.FEMALE
                                        selectedVoiceName = selectedAvailability?.femaleVoice?.name.orEmpty()
                                    }
                                    triggerPreview(VoiceGenderPreference.FEMALE)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 3. Voice Preview Text + Animated Waveform
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.voice_settings_preview_section),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = samplePhrase,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        color = colors.purpleAccent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("voice_preview_phrase")
                    )

                    VoicePreviewWaveform(isSpeaking = isSpeaking)

                    if (ttsFeedbackMessage != null) {
                        Text(
                            text = ttsFeedbackMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.roseAccent,
                            modifier = Modifier.testTag("voice_settings_error_text")
                        )
                    }
                }

                // 4. Speed / Pitch / Volume Sliders Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.glassBorderLight)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VoiceGradientSliderRow(
                            label = stringResource(R.string.voice_settings_speed_label),
                            valueText = String.format(Locale.US, "%.1fx", speechSpeed),
                            value = speechSpeed,
                            valueRange = 0.5f..2.0f,
                            onValueChange = { speechSpeed = it },
                            testTag = "speech_speed_slider",
                            bottomLabels = listOf("Slow", "Normal", "Fast")
                        )

                        VoiceGradientSliderRow(
                            label = stringResource(R.string.voice_settings_pitch_label),
                            valueText = String.format(Locale.US, "%.1fx", speechPitch),
                            value = speechPitch,
                            valueRange = 0.5f..2.0f,
                            onValueChange = { speechPitch = it },
                            testTag = "speech_pitch_slider"
                        )

                        VoiceGradientSliderRow(
                            label = stringResource(R.string.voice_settings_volume_label),
                            valueText = "${(speechVolume * 100f).roundToInt()}%",
                            value = speechVolume,
                            valueRange = 0.0f..1.0f,
                            onValueChange = { speechVolume = it },
                            testTag = "speech_volume_slider"
                        )
                    }
                }

                // 5. Advanced Voice Options Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.glassBorderLight)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.voice_settings_advanced_section),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )

                        VoiceToggleRow(
                            label = stringResource(R.string.voice_settings_auto_announce),
                            checked = autoAnnouncement,
                            onCheckedChange = { autoAnnouncement = it },
                            testTag = "auto_voice_switch"
                        )

                        VoiceToggleRow(
                            label = stringResource(R.string.voice_settings_repeat_announce),
                            checked = repeatAnnouncement,
                            onCheckedChange = { repeatAnnouncement = it },
                            testTag = "repeat_voice_switch"
                        )
                    }
                }
            }

            // Bottom Action Row: Test Voice & Save Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.cardSurface)
                        .border(
                            width = 1.5.dp,
                            color = colors.violetAmbient,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            if (isSpeaking && previewingGender == null) {
                                catalogController.stopSpeaking()
                                isSpeaking = false
                            } else {
                                triggerPreview(targetGender = null)
                            }
                        }
                        .testTag("test_voice_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSpeaking && previewingGender == null) {
                            stringResource(R.string.preview_voice_speaking)
                        } else {
                            stringResource(R.string.voice_settings_test_button)
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        color = colors.purpleAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = colors.electricBlueBright,
                            spotColor = colors.electricBlueBright
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(colors.electricBlueBright, colors.electricBlue)
                            )
                        )
                        .clickable {
                            catalogController.stopSpeaking()
                            val persistedVoiceName = selectedVoiceName.ifBlank {
                                VoiceGenderClassifier.resolveBestVoiceForPreferences(
                                    availability = selectedAvailability,
                                    preferredGender = selectedGender,
                                    preferredVoiceName = ""
                                )?.name.orEmpty()
                            }
                            onSaveVoiceSettings(
                                catalog.activeEnginePackage.ifBlank { selectedEnginePackage },
                                selectedLanguage,
                                selectedGender,
                                persistedVoiceName,
                                speechSpeed,
                                speechPitch,
                                speechVolume,
                                autoAnnouncement,
                                repeatAnnouncement
                            )
                            onNavigateBack()
                        }
                        .testTag("save_voice_settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.voice_settings_save_button),
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = TaskVoiceTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = colors.textSecondary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.electricBlueBright,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.progressTrack
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

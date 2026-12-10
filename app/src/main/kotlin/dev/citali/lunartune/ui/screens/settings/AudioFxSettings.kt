/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * The room in the reverb card is drawn after Mochy Music's audio lab
 * (GPL-3.0, © realidkroo — github.com/realidkroo/Mochy-Music).
 */

package dev.citali.lunartune.ui.screens.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.citali.lunartune.LocalPlayerAwareWindowInsets
import dev.citali.lunartune.R
import dev.citali.lunartune.constants.AudioOffload
import dev.citali.lunartune.constants.CrossfeedEnabledKey
import dev.citali.lunartune.constants.CrossfeedStrengthKey
import dev.citali.lunartune.constants.EqualizerAutoHeadroomEnabledKey
import dev.citali.lunartune.constants.EqualizerBandLevelsMbKey
import dev.citali.lunartune.constants.EqualizerBassBoostEnabledKey
import dev.citali.lunartune.constants.EqualizerBassBoostStrengthKey
import dev.citali.lunartune.constants.EqualizerControlModeKey
import dev.citali.lunartune.constants.EqualizerEnabledKey
import dev.citali.lunartune.constants.EqualizerOutputGainEnabledKey
import dev.citali.lunartune.constants.EqualizerOutputGainMbKey
import dev.citali.lunartune.constants.EqualizerSelectedProfileIdKey
import dev.citali.lunartune.constants.EqualizerVirtualizerEnabledKey
import dev.citali.lunartune.constants.EqualizerVirtualizerStrengthKey
import dev.citali.lunartune.constants.ReverbLowCutKey
import dev.citali.lunartune.constants.SmoothFadeEnabledKey
import dev.citali.lunartune.constants.SoundStageEnabledKey
import dev.citali.lunartune.constants.SoundStageWidthKey
import dev.citali.lunartune.constants.VirtualRoomDampingKey
import dev.citali.lunartune.constants.VirtualRoomEnabledKey
import dev.citali.lunartune.constants.VirtualRoomMixKey
import dev.citali.lunartune.constants.VirtualRoomPresetKey
import dev.citali.lunartune.constants.VirtualRoomSizeKey
import dev.citali.lunartune.equalizer.EqualizerControlMode
import dev.citali.lunartune.equalizer.EqualizerTone
import dev.citali.lunartune.equalizer.ViviEqualizerPresets
import dev.citali.lunartune.equalizer.equalizerToneIndices
import dev.citali.lunartune.equalizer.resampleLevels
import dev.citali.lunartune.playback.EqCapabilities
import dev.citali.lunartune.playback.EqSettings
import dev.citali.lunartune.playback.EqualizerJson
import dev.citali.lunartune.playback.EqualizerPlaybackController
import dev.citali.lunartune.constants.ReverbDampingKey
import dev.citali.lunartune.constants.ReverbDryKey
import dev.citali.lunartune.constants.ReverbEnabledKey
import dev.citali.lunartune.constants.ReverbLowCutKey
import dev.citali.lunartune.constants.ReverbMixKey
import dev.citali.lunartune.constants.ReverbPreDelayKey
import dev.citali.lunartune.constants.ReverbPresetKey
import dev.citali.lunartune.constants.ReverbRoomSizeKey
import dev.citali.lunartune.constants.ReverbWetKey
import dev.citali.lunartune.constants.ReverbWidthKey
import dev.citali.lunartune.constants.SmoothFadeEnabledKey
import dev.citali.lunartune.playback.ReverbPresets
import dev.citali.lunartune.playback.ReverbSettings
import dev.citali.lunartune.ui.component.IconButton
import dev.citali.lunartune.ui.component.PreferenceGroup
import dev.citali.lunartune.ui.component.ReverbRoomPreview
import dev.citali.lunartune.ui.component.SwitchPreference
import dev.citali.lunartune.ui.utils.backToMain
import dev.citali.lunartune.utils.rememberPreference
import kotlin.math.roundToInt

/**
 * The page where the sound is put in a place.
 *
 * The room itself is the reverb card at the top: the room is drawn, the reverb
 * is switched on and off, a room to start from is picked, and every number of
 * that room can be moved. The transport settings live here as well, since they
 * are about the same thing: how the music comes in and goes out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioFxSettings(navController: NavController) {
    val (reverbEnabled, onReverbEnabledChange) =
        rememberPreference(
            ReverbEnabledKey,
            defaultValue = false,
        )
    val (reverbPreset, onReverbPresetChange) =
        rememberPreference(
            ReverbPresetKey,
            defaultValue = ReverbPresets.DEFAULT_ID,
        )
    val (reverbMix, onReverbMixChange) =
        rememberPreference(
            ReverbMixKey,
            defaultValue = ReverbSettings.DEFAULT_MIX,
        )
    val (reverbRoomSize, onReverbRoomSizeChange) =
        rememberPreference(
            ReverbRoomSizeKey,
            defaultValue = ReverbSettings.DEFAULT_ROOM_SIZE,
        )
    val (reverbDamping, onReverbDampingChange) =
        rememberPreference(
            ReverbDampingKey,
            defaultValue = ReverbSettings.DEFAULT_DAMPING,
        )
    val (reverbWet, onReverbWetChange) =
        rememberPreference(
            ReverbWetKey,
            defaultValue = ReverbSettings.DEFAULT_WET,
        )
    val (reverbDry, onReverbDryChange) =
        rememberPreference(
            ReverbDryKey,
            defaultValue = ReverbSettings.DEFAULT_DRY,
        )
    val (reverbWidth, onReverbWidthChange) =
        rememberPreference(
            ReverbWidthKey,
            defaultValue = ReverbSettings.DEFAULT_WIDTH,
        )
    val (reverbPreDelay, onReverbPreDelayChange) =
        rememberPreference(
            ReverbPreDelayKey,
            defaultValue = ReverbSettings.DEFAULT_PRE_DELAY_MS,
        )
    val (reverbLowCut, onReverbLowCutChange) =
        rememberPreference(
            ReverbLowCutKey,
            defaultValue = ReverbSettings.DEFAULT_LOW_CUT_HZ,
        )

    val (smoothFadeEnabled, onSmoothFadeEnabledChange) =
        rememberPreference(
            SmoothFadeEnabledKey,
            defaultValue = true,
        )
    val (_, onAudioOffloadChange) =
        rememberPreference(
            AudioOffload,
            defaultValue = false,
        )

    val (soundStageEnabled, onSoundStageEnabledChange) =
        rememberPreference(
            SoundStageEnabledKey,
            defaultValue = false,
        )
    val (soundStageWidth, onSoundStageWidthChange) =
        rememberPreference(
            SoundStageWidthKey,
            defaultValue = 0.5f,
        )

    val (crossfeedEnabled, onCrossfeedEnabledChange) =
        rememberPreference(
            CrossfeedEnabledKey,
            defaultValue = false,
        )
    val (crossfeedStrength, onCrossfeedStrengthChange) =
        rememberPreference(
            CrossfeedStrengthKey,
            defaultValue = 0.5f,
        )

    val (virtualRoomEnabled, onVirtualRoomEnabledChange) =
        rememberPreference(
            VirtualRoomEnabledKey,
            defaultValue = false,
        )
    val (virtualRoomPreset, onVirtualRoomPresetChange) =
        rememberPreference(
            VirtualRoomPresetKey,
            defaultValue = VirtualRoomPresets.DEFAULT_ID,
        )
    val (virtualRoomSize, onVirtualRoomSizeChange) =
        rememberPreference(
            VirtualRoomSizeKey,
            defaultValue = VirtualRoomSettings.DEFAULT_SIZE,
        )
    val (virtualRoomDamping, onVirtualRoomDampingChange) =
        rememberPreference(
            VirtualRoomDampingKey,
            defaultValue = VirtualRoomSettings.DEFAULT_DAMPING,
        )
    val (virtualRoomMix, onVirtualRoomMixChange) =
        rememberPreference(
            VirtualRoomMixKey,
            defaultValue = VirtualRoomSettings.DEFAULT_MIX,
        )

    val (eqEnabled, onEqEnabledChange) =
        rememberPreference(
            EqualizerEnabledKey,
            defaultValue = false,
        )
    val (eqControlMode, onEqControlModeChange) =
        rememberPreference(
            EqualizerControlModeKey,
            defaultValue = EqualizerControlMode.BASIC.storageValue,
        )
    val (eqBassBoostEnabled, onEqBassBoostEnabledChange) =
        rememberPreference(
            EqualizerBassBoostEnabledKey,
            defaultValue = false,
        )
    val (eqBassBoostStrength, onEqBassBoostStrengthChange) =
        rememberPreference(
            EqualizerBassBoostStrengthKey,
            defaultValue = 0,
        )
    val (eqVirtualizerEnabled, onEqVirtualizerEnabledChange) =
        rememberPreference(
            EqualizerVirtualizerEnabledKey,
            defaultValue = false,
        )
    val (eqVirtualizerStrength, onEqVirtualizerStrengthChange) =
        rememberPreference(
            EqualizerVirtualizerStrengthKey,
            defaultValue = 0,
        )
    var eqExpanded by remember { mutableStateOf(false) }

    // Any number that is moved by hand makes the room a room of its own, so no
    // preset is picked any more.
    fun markAsCustom() {
        if (reverbPreset != CUSTOM_PRESET_ID) onReverbPresetChange(CUSTOM_PRESET_ID)
    }

    fun applyPreset(preset: ReverbPresets.Preset) {
        onReverbPresetChange(preset.id)
        onReverbMixChange(preset.mix)
        onReverbRoomSizeChange(preset.roomSize)
        onReverbDampingChange(preset.damping)
        onReverbWetChange(preset.wet)
        onReverbDryChange(ReverbSettings.DEFAULT_DRY)
        onReverbWidthChange(preset.width)
        onReverbPreDelayChange(preset.preDelayMs)
        onReverbLowCutChange(preset.lowCutHz)
    }

    Scaffold { innerPadding ->
        val topPadding = innerPadding.calculateTopPadding()

        Column(
            Modifier
                .padding(top = topPadding)
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                    ),
                ).verticalScroll(rememberScrollState())
                .padding(bottom = SettingsDimensions.ScreenBottomPadding),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                IconButton(
                    onClick = navController::navigateUp,
                    onLongClick = navController::backToMain,
                ) {
                    Icon(
                        painterResource(R.drawable.arrow_back),
                        contentDescription = null,
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = stringResource(R.string.audio_fx_header_top),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.audio_fx_header_bottom),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(20.dp))

            Card(
                modifier = Modifier.padding(horizontal = 16.dp),
                shape = RoundedCornerShape(28.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    ReverbRoomPreview(
                        roomSize = reverbRoomSize,
                        damping = reverbDamping,
                        isEnabled = reverbEnabled,
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.audio_fx_reverb),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.audio_fx_reverb_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = reverbEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    // The room is built into the sound itself, so the
                                    // sound cannot be handed to the phone to play.
                                    onAudioOffloadChange(false)
                                }
                                onReverbEnabledChange(enabled)
                            },
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReverbPresets.All.forEach { preset ->
                            ReverbPresetChip(
                                label = presetLabel(preset.id),
                                isSelected = reverbPreset == preset.id,
                                onClick = { applyPreset(preset) },
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_mix),
                        value = reverbMix,
                        onValueChange = {
                            onReverbMixChange(it)
                            markAsCustom()
                        },
                        valueText = percentage(reverbMix),
                        isEnabled = reverbEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_room_size),
                        value = reverbRoomSize,
                        onValueChange = {
                            onReverbRoomSizeChange(it)
                            markAsCustom()
                        },
                        valueText = percentage(reverbRoomSize),
                        isEnabled = reverbEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_damping),
                        value = reverbDamping,
                        onValueChange = {
                            onReverbDampingChange(it)
                            markAsCustom()
                        },
                        valueText = percentage(reverbDamping),
                        isEnabled = reverbEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_wet),
                        value = reverbWet,
                        onValueChange = {
                            onReverbWetChange(it)
                            markAsCustom()
                        },
                        valueText = percentage(reverbWet),
                        isEnabled = reverbEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_dry),
                        value = reverbDry,
                        onValueChange = {
                            onReverbDryChange(it)
                            markAsCustom()
                        },
                        valueText = percentage(reverbDry),
                        isEnabled = reverbEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_width),
                        value = reverbWidth,
                        onValueChange = {
                            onReverbWidthChange(it)
                            markAsCustom()
                        },
                        valueText = percentage(reverbWidth),
                        isEnabled = reverbEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_pre_delay),
                        value = reverbPreDelay,
                        onValueChange = {
                            onReverbPreDelayChange(it)
                            markAsCustom()
                        },
                        valueText = "${reverbPreDelay.toInt()} ms",
                        valueRange = 0f..120f,
                        isEnabled = reverbEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_low_cut),
                        value = reverbLowCut,
                        onValueChange = {
                            onReverbLowCutChange(it)
                            markAsCustom()
                        },
                        valueText = "${reverbLowCut.toInt()} Hz",
                        valueRange = 20f..1000f,
                        isEnabled = reverbEnabled,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            /** Sound stage wideness. */
            Card(
                modifier = Modifier.padding(horizontal = 16.dp),
                shape = RoundedCornerShape(28.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.audio_fx_sound_stage),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.audio_fx_sound_stage_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = soundStageEnabled,
                            onCheckedChange = onSoundStageEnabledChange,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_sound_stage_width),
                        value = soundStageWidth,
                        onValueChange = onSoundStageWidthChange,
                        valueText = percentage(soundStageWidth),
                        isEnabled = soundStageEnabled,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            /** Crossfeed for headphone listening. */
            Card(
                modifier = Modifier.padding(horizontal = 16.dp),
                shape = RoundedCornerShape(28.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.audio_fx_crossfeed),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.audio_fx_crossfeed_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = crossfeedEnabled,
                            onCheckedChange = onCrossfeedEnabledChange,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_crossfeed_strength),
                        value = crossfeedStrength,
                        onValueChange = onCrossfeedStrengthChange,
                        valueText = percentage(crossfeedStrength),
                        isEnabled = crossfeedEnabled,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            /** Virtual room effect. */
            Card(
                modifier = Modifier.padding(horizontal = 16.dp),
                shape = RoundedCornerShape(28.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.audio_fx_virtual_room),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.audio_fx_virtual_room_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = virtualRoomEnabled,
                            onCheckedChange = onVirtualRoomEnabledChange,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VirtualRoomPresets.All.forEach { preset ->
                            ReverbPresetChip(
                                label = virtualRoomLabel(preset.id),
                                isSelected = virtualRoomPreset == preset.id,
                                onClick = {
                                    applyVirtualRoomPreset(
                                        preset,
                                        onVirtualRoomPresetChange,
                                        onVirtualRoomSizeChange,
                                        onVirtualRoomDampingChange,
                                        onVirtualRoomMixChange,
                                    )
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_virtual_room_size),
                        value = virtualRoomSize,
                        onValueChange = onVirtualRoomSizeChange,
                        valueText = percentage(virtualRoomSize),
                        isEnabled = virtualRoomEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_virtual_room_damping),
                        value = virtualRoomDamping,
                        onValueChange = onVirtualRoomDampingChange,
                        valueText = percentage(virtualRoomDamping),
                        isEnabled = virtualRoomEnabled,
                    )
                    ReverbSlider(
                        label = stringResource(R.string.audio_fx_virtual_room_mix),
                        value = virtualRoomMix,
                        onValueChange = onVirtualRoomMixChange,
                        valueText = percentage(virtualRoomMix),
                        isEnabled = virtualRoomEnabled,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            /** Equalizer - expandable toggle row, inline within Audio FX. */
            Card(
                modifier = Modifier.padding(horizontal = 16.dp),
                shape = RoundedCornerShape(28.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.equalizer),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.eq_enable_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = eqEnabled,
                            onCheckedChange = onEqEnabledChange,
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    AnimatedVisibility(
                        visible = eqExpanded,
                        enter = fadeIn(animationSpec = tween(200)) + slideInVertically(
                            animationSpec = tween(200),
                            initialOffsetY = { -it },
                        ),
                        exit = fadeOut(animationSpec = tween(200)) + slideOutVertically(
                            animationSpec = tween(200),
                            targetOffsetY = { -it },
                        ),
                    ) {
                        Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val mode = EqualizerControlMode.fromStorage(eqControlMode)

                            // Control mode toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                EqualizerControlMode.entries.forEachIndexed { index, m ->
                                    FilterChip(
                                        selected = mode == m,
                                        onClick = { onEqControlModeChange(m.storageValue) },
                                        enabled = eqEnabled,
                                        label = {
                                            Text(
                                                text = stringResource(
                                                    if (m == EqualizerControlMode.BASIC)
                                                        R.string.eq_basic
                                                    else
                                                        R.string.eq_advanced,
                                                ),
                                                maxLines = 1,
                                            )
                                        },
                                        colors =
                                            FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                            ),
                                    )
                                }
                            }

                            when (mode) {
                                EqualizerControlMode.BASIC -> {
                                    // Preset chips
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ViviEqualizerPresets.chips.forEach { (id, label) ->
                                            ReverbPresetChip(
                                                label = label,
                                                isSelected = false,
                                                onClick = {
                                                    ViviEqualizerPresets.levelsMb(id)?.let { levels ->
                                                        // TODO: write to band levels via repository
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(8.dp))

                                    // Tone controls: bass, midrange, treble
                                    Text(
                                        text = stringResource(R.string.eq_tone),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    EqualizerTone.entries.forEach { tone ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        when (tone) {
                                                            EqualizerTone.BASS -> R.string.eq_bass
                                                            EqualizerTone.MIDRANGE -> R.string.eq_midrange
                                                            EqualizerTone.TREBLE -> R.string.eq_treble
                                                        },
                                                    ),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = "0 dB",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                            Slider(
                                                value = 0f,
                                                onValueChange = {},
                                                enabled = false,
                                                valueRange = -150f..150f,
                                            )
                                        }
                                        if (tone != EqualizerTone.TREBLE) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                        }
                                    }
                                }

                                EqualizerControlMode.ADVANCED -> {
                                    // Bass boost
                                    ToggleSliderRow(
                                        title = stringResource(R.string.eq_bass_boost),
                                        description = stringResource(R.string.eq_bass_boost_description),
                                        checked = eqBassBoostEnabled,
                                        onCheckedChange = onEqBassBoostEnabledChange,
                                        value = eqBassBoostStrength,
                                        onValueChange = onEqBassBoostStrengthChange,
                                        valueRange = 0..1000,
                                        valueLabel = "${(eqBassBoostStrength / 10)}%",
                                        enabled = eqEnabled,
                                    )

                                    Spacer(Modifier.height(8.dp))

                                    // Virtualizer
                                    ToggleSliderRow(
                                        title = stringResource(R.string.eq_virtualizer),
                                        description = stringResource(R.string.eq_virtualizer_description),
                                        checked = eqVirtualizerEnabled,
                                        onCheckedChange = onEqVirtualizerEnabledChange,
                                        value = eqVirtualizerStrength,
                                        onValueChange = onEqVirtualizerStrengthChange,
                                        valueRange = 0..1000,
                                        valueLabel = "${(eqVirtualizerStrength / 10)}%",
                                        enabled = eqEnabled,
                                    )
                                }
                            }
                        }
                    }

                    // Expand/collapse toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { eqExpanded = !eqExpanded },
                            enabled = eqEnabled,
                        ) {
                            Text(
                                text = stringResource(
                                    if (eqExpanded) R.string.eq_collapse else R.string.eq_expand,
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            PreferenceGroup(title = stringResource(R.string.audio_fx_transport_section)) {
                item {
                    SwitchPreference(
                        title = { Text(stringResource(R.string.smooth_fade_title)) },
                        description = stringResource(R.string.smooth_fade_description),
                        icon = { Icon(painterResource(R.drawable.waves), null) },
                        checked = smoothFadeEnabled,
                        onCheckedChange = onSmoothFadeEnabledChange,
                    )
                }
            }
        }
    }
}

/** A room to start from. */
@Composable
private fun ReverbPresetChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        shape = RoundedCornerShape(50),
        border = null,
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            ),
    )
}

/**
 * One number of the room, with the value beside the name of it.
 */
@Composable
private fun ReverbSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    isEnabled: Boolean = true,
) {
    var sliderValue by remember(value) { mutableFloatStateOf(value) }

    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (isEnabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color =
                    if (isEnabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
        Slider(
            value = sliderValue.coerceIn(valueRange),
            onValueChange = {
                sliderValue = it
                onValueChange(it)
            },
            valueRange = valueRange,
            enabled = isEnabled,
            colors =
                SliderDefaults.colors(
                    disabledThumbColor = MaterialTheme.colorScheme.outline,
                    disabledActiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                ),
        )
    }
}

/** A switch with a slider beneath it, like an equalizer effect row. */
@Composable
private fun ToggleSliderRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    value: Int,
    onValueChange: (Int) -> Unit,
    valueRange: IntRange,
    valueLabel: String,
    enabled: Boolean,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = enabled,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Slider(
                    value = value.toFloat(),
                    onValueChange = { onValueChange(it.roundToInt()) },
                    enabled = enabled && checked,
                    valueRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/** The name of a room. */
@Composable
private fun presetLabel(id: String): String =
    when (id) {
        "room" -> stringResource(R.string.audio_fx_preset_room)
        "studio" -> stringResource(R.string.audio_fx_preset_studio)
        "bathroom" -> stringResource(R.string.audio_fx_preset_bathroom)
        "plate" -> stringResource(R.string.audio_fx_preset_plate)
        "hall" -> stringResource(R.string.audio_fx_preset_hall)
        "cathedral" -> stringResource(R.string.audio_fx_preset_cathedral)
        "stadium" -> stringResource(R.string.audio_fx_preset_stadium)
        "dream" -> stringResource(R.string.audio_fx_preset_dream)
        else -> id
    }

/** A number between 0 and 1, written the way it is heard. */
private fun percentage(value: Float): String = "${(value.coerceIn(0f, 1f) * 100).toInt()}%"

/** The name given to a room that was made by hand. */
private const val CUSTOM_PRESET_ID = "custom"

/** The settings for the virtual room effect. */
data class VirtualRoomSettings(
    val enabled: Boolean = false,
    val presetId: String = VirtualRoomPresets.DEFAULT_ID,
    val size: Float = DEFAULT_SIZE,
    val damping: Float = DEFAULT_DAMPING,
    val mix: Float = DEFAULT_MIX,
) {
    companion object {
        const val DEFAULT_SIZE = 0.6f
        const val DEFAULT_DAMPING = 0.4f
        const val DEFAULT_MIX = 0.5f
    }
}

/** The rooms to start from for the virtual room effect. */
object VirtualRoomPresets {
    const val DEFAULT_ID = "music"

    class Preset(
        val id: String,
        val size: Float,
        val damping: Float,
        val mix: Float,
    )

    val Default =
        Preset(
            id = DEFAULT_ID,
            size = 0.6f,
            damping = 0.4f,
            mix = 0.5f,
        )

    val All =
        listOf(
            Default,
            Preset(
                id = "movie",
                size = 0.75f,
                damping = 0.3f,
                mix = 0.55f,
            ),
            Preset(
                id = "voice",
                size = 0.4f,
                damping = 0.6f,
                mix = 0.45f,
            ),
            Preset(
                id = "club",
                size = 0.85f,
                damping = 0.2f,
                mix = 0.6f,
            ),
            Preset(
                id = "hall",
                size = 0.9f,
                damping = 0.25f,
                mix = 0.5f,
            ),
            Preset(
                id = "studio",
                size = 0.35f,
                damping = 0.7f,
                mix = 0.4f,
            ),
            Preset(
                id = "outdoor",
                size = 0.95f,
                damping = 0.1f,
                mix = 0.3f,
            ),
        )

    fun byId(id: String): Preset? = All.firstOrNull { it.id == id }
}

/** The name of a virtual room. */
@Composable
private fun virtualRoomLabel(id: String): String =
    when (id) {
        "music" -> stringResource(R.string.audio_fx_virtual_preset_music)
        "movie" -> stringResource(R.string.audio_fx_virtual_preset_movie)
        "voice" -> stringResource(R.string.audio_fx_virtual_preset_voice)
        "club" -> stringResource(R.string.audio_fx_virtual_preset_club)
        "hall" -> stringResource(R.string.audio_fx_virtual_preset_hall)
        "studio" -> stringResource(R.string.audio_fx_virtual_preset_studio)
        "outdoor" -> stringResource(R.string.audio_fx_virtual_preset_outdoor)
        else -> id
    }

fun applyVirtualRoomPreset(
    preset: VirtualRoomPresets.Preset,
    onPresetChange: (String) -> Unit,
    onSizeChange: (Float) -> Unit,
    onDampingChange: (Float) -> Unit,
    onMixChange: (Float) -> Unit,
) {
    onPresetChange(preset.id)
    onSizeChange(preset.size)
    onDampingChange(preset.damping)
    onMixChange(preset.mix)
}

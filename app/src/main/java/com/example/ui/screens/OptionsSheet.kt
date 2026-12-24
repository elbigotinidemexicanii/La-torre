package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AspectRatioMode
import com.example.data.GameSettings
import com.example.data.VisualFilterMode

@Composable
fun OptionsOverlay(
    settings: GameSettings,
    micPermissionGranted: Boolean,
    onRequestMic: () -> Unit,
    onToggleMic: (Boolean) -> Unit,
    onMicSensitivity: (Float) -> Unit,
    onVolume: (Float) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onAspectRatio: (AspectRatioMode) -> Unit,
    onVisualFilter: (VisualFilterMode) -> Unit,
    onToggleVhs: (Boolean) -> Unit,
    onToggleGrain: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.options_title).uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("options_close_icon"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.options_close),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    // Left column: Audio & Mic
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle(stringResource(R.string.options_audio_mic))

                        OptionToggleRow(
                            label = stringResource(R.string.options_mic_enabled),
                            checked = settings.micEnabled && micPermissionGranted,
                            onCheckedChange = { enable ->
                                if (enable && !micPermissionGranted) {
                                    onRequestMic()
                                    onToggleMic(true)
                                } else {
                                    onToggleMic(enable)
                                }
                            },
                        )

                        OptionSliderRow(
                            label = stringResource(R.string.options_mic_sensitivity),
                            value = settings.micSensitivity,
                            onValueChange = onMicSensitivity,
                            enabled = settings.micEnabled && micPermissionGranted,
                        )

                        OptionSliderRow(
                            label = stringResource(R.string.options_volume),
                            value = settings.masterVolume,
                            onValueChange = onVolume,
                            enabled = true,
                        )

                        OptionToggleRow(
                            label = stringResource(R.string.options_haptics),
                            checked = settings.hapticsEnabled,
                            onCheckedChange = onToggleHaptics,
                        )
                    }

                    // Right column: Aspect Ratio & Filters
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle(stringResource(R.string.options_display))

                        Text(
                            text = stringResource(R.string.options_aspect_ratio),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OptionChip(
                                label = stringResource(R.string.options_aspect_16_9),
                                selected = settings.aspectRatio == AspectRatioMode.RATIO_16_9,
                                onClick = { onAspectRatio(AspectRatioMode.RATIO_16_9) },
                                modifier = Modifier.weight(1f),
                            )
                            OptionChip(
                                label = stringResource(R.string.options_aspect_4_3),
                                selected = settings.aspectRatio == AspectRatioMode.RATIO_4_3,
                                onClick = { onAspectRatio(AspectRatioMode.RATIO_4_3) },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Text(
                            text = stringResource(R.string.options_filter),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OptionChip(
                                label = stringResource(R.string.options_filter_normal),
                                selected = settings.visualFilter == VisualFilterMode.NORMAL,
                                onClick = { onVisualFilter(VisualFilterMode.NORMAL) },
                                modifier = Modifier.weight(1f),
                            )
                            OptionChip(
                                label = "B/N",
                                selected = settings.visualFilter == VisualFilterMode.BLACK_AND_WHITE,
                                onClick = { onVisualFilter(VisualFilterMode.BLACK_AND_WHITE) },
                                modifier = Modifier.weight(0.8f),
                            )
                            OptionChip(
                                label = stringResource(R.string.options_filter_sepia),
                                selected = settings.visualFilter == VisualFilterMode.SEPIA,
                                onClick = { onVisualFilter(VisualFilterMode.SEPIA) },
                                modifier = Modifier.weight(0.9f),
                            )
                        }

                        OptionToggleRow(
                            label = stringResource(R.string.options_vhs),
                            checked = settings.vhsEffect,
                            onCheckedChange = onToggleVhs,
                        )
                        OptionToggleRow(
                            label = stringResource(R.string.options_grain),
                            checked = settings.filmGrain,
                            onCheckedChange = onToggleGrain,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionTitle(stringResource(R.string.options_controls))
                    Text(
                        text = stringResource(R.string.options_controls_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("options_done_button"),
                ) {
                    Text(stringResource(R.string.options_close).uppercase())
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun OptionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun OptionSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    enabled: Boolean,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = 0.05f..1f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else Color.Black.copy(alpha = 0.35f)
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(6.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

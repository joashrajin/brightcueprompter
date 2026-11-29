package com.brightcue.teleprompter.ui.prompter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brightcue.teleprompter.data.model.PrompterSettings
import com.brightcue.teleprompter.speech.engine.EngineAvailability
import com.brightcue.teleprompter.ui.theme.CueGold
import com.brightcue.teleprompter.ui.theme.CueGoldBorder
import com.brightcue.teleprompter.ui.theme.CueGoldDim
import com.brightcue.teleprompter.ui.theme.HairlineBorder
import com.brightcue.teleprompter.ui.theme.LiveEmerald
import com.brightcue.teleprompter.ui.theme.MutedSlate
import com.brightcue.teleprompter.ui.theme.ObsidianBg
import com.brightcue.teleprompter.ui.theme.ObsidianElevated
import com.brightcue.teleprompter.ui.theme.ObsidianSurface
import com.brightcue.teleprompter.ui.theme.SpokenSlate
import com.brightcue.teleprompter.ui.theme.WarmIvory
import kotlin.math.abs
import kotlin.math.roundToInt
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrompterSettingsSheet(
    settings: PrompterSettings,
    engineAvailability: EngineAvailability,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onHorizontalMarginChange: (Float) -> Unit,
    onScrollWpmChange: (Int) -> Unit,
    onEyeLineChange: (Float) -> Unit,
    onCountdownChange: (Int) -> Unit,
    onUseSerifChange: (Boolean) -> Unit,
    onMirrorChange: (Boolean) -> Unit,
    onDownloadAi: () -> Unit,
    onRefreshAi: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = WarmIvory
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Stage Settings",
                style = MaterialTheme.typography.titleLarge,
                color = WarmIvory
            )

            SettingSliderRow(
                label = "Text Size",
                valueLabel = "${settings.fontSizeSp.roundToInt()} sp",
                value = settings.fontSizeSp,
                valueRange = PrompterSettings.MIN_FONT_SIZE_SP..PrompterSettings.MAX_FONT_SIZE_SP,
                onValueChange = onFontSizeChange
            )

            SettingSliderRow(
                label = "Line Spacing",
                valueLabel = String.format(Locale.US, "%.2fx", settings.lineHeightMultiplier),
                value = settings.lineHeightMultiplier,
                valueRange = PrompterSettings.MIN_LINE_HEIGHT..PrompterSettings.MAX_LINE_HEIGHT,
                onValueChange = onLineHeightChange
            )

            SettingSliderRow(
                label = "Side Margins",
                valueLabel = "${settings.horizontalMarginDp.roundToInt()} dp",
                value = settings.horizontalMarginDp,
                valueRange = PrompterSettings.MIN_MARGIN_DP..PrompterSettings.MAX_MARGIN_DP,
                onValueChange = onHorizontalMarginChange
            )

            SettingSliderRow(
                label = "Timed Speed",
                valueLabel = "${settings.scrollWpm} WPM",
                value = settings.scrollWpm.toFloat(),
                valueRange = PrompterSettings.MIN_WPM.toFloat()..PrompterSettings.MAX_WPM.toFloat(),
                onValueChange = { onScrollWpmChange(it.roundToInt()) }
            )

            SegmentedOptionRow(
                label = "Eye-Line Position",
                options = PrompterSettings.EYE_LINE_PRESETS.map { it.first },
                selectedIndex = PrompterSettings.EYE_LINE_PRESETS.indexOfFirst {
                    abs(it.second - settings.eyeLineFraction) < 0.04f
                }.let { if (it < 0) 1 else it },
                onSelect = { idx ->
                    onEyeLineChange(PrompterSettings.EYE_LINE_PRESETS[idx].second)
                }
            )

            SegmentedOptionRow(
                label = "Countdown",
                options = PrompterSettings.COUNTDOWN_PRESETS.map { if (it == 0) "Off" else "${it}s" },
                selectedIndex = PrompterSettings.COUNTDOWN_PRESETS.indexOf(settings.countdownSeconds)
                    .coerceAtLeast(0),
                onSelect = { idx ->
                    onCountdownChange(PrompterSettings.COUNTDOWN_PRESETS[idx])
                }
            )

            SegmentedOptionRow(
                label = "Typeface",
                options = listOf("Sans", "Serif"),
                selectedIndex = if (settings.useSerifFont) 1 else 0,
                onSelect = { idx -> onUseSerifChange(idx == 1) }
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianElevated,
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mirror Display",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmIvory
                        )
                        Text(
                            text = "Flip script horizontally for glass teleprompter rigs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate
                        )
                    }
                    Switch(
                        checked = settings.mirrorHorizontal,
                        onCheckedChange = onMirrorChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = CueGold,
                            uncheckedThumbColor = MutedSlate,
                            uncheckedTrackColor = ObsidianSurface
                        )
                    )
                }
            }

            AiDiagnosticCard(
                availability = engineAvailability,
                onDownload = onDownloadAi,
                onRefresh = onRefreshAi
            )
        }
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = WarmIvory
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = CueGold
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = CueGold,
                activeTrackColor = CueGold,
                inactiveTrackColor = ObsidianElevated
            )
        )
    }
}

@Composable
private fun SegmentedOptionRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = WarmIvory
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEachIndexed { index, title ->
                val selected = index == selectedIndex
                Surface(
                    onClick = { onSelect(index) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) CueGoldDim else ObsidianElevated,
                    border = BorderStroke(1.dp, if (selected) CueGoldBorder else HairlineBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) CueGold else MutedSlate,
                        modifier = Modifier
                            .padding(vertical = 10.dp)
                            .fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AiDiagnosticCard(
    availability: EngineAvailability,
    onDownload: () -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = CueGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Voice AI Engine",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh AI status",
                        tint = MutedSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            when (availability) {
                EngineAvailability.Checking -> {
                    Text(
                        text = "Checking on-device speech capabilities...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }

                is EngineAvailability.Ready -> {
                    Text(
                        text = availability.kind.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (availability.kind.isOnDevice) LiveEmerald else CueGold
                    )
                    Text(
                        text = if (availability.kind.isOnDevice) {
                            "Runs on your device. If it can't start, BrightCue may switch to system speech, which can send audio to your speech provider. The stage label shows which is active."
                        } else {
                            "Using system speech, which can send audio to your speech provider. Timed mode needs no microphone."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }

                is EngineAvailability.Downloadable -> {
                    Text(
                        text = "${availability.kind.displayName} is available to download.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmIvory
                    )
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CueGold,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download On-Device Model")
                    }
                }

                is EngineAvailability.Downloading -> {
                    Text(
                        text = "Downloading ${availability.kind.badgeLabel} model...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CueGold
                    )
                    val progress = availability.progress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = CueGold,
                            trackColor = ObsidianSurface
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = CueGold,
                            trackColor = ObsidianSurface
                        )
                    }
                }

                is EngineAvailability.Unavailable -> {
                    Text(
                        text = availability.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SpokenSlate
                    )
                }
            }
        }
    }
}

package com.brightcue.teleprompter.ui.prompter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TabletMac
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.data.model.ModeStageProfile
import com.brightcue.teleprompter.data.model.PrompterSettings
import com.brightcue.teleprompter.data.model.StageMode
import com.brightcue.teleprompter.data.model.StageModeDefaults
import com.brightcue.teleprompter.data.model.TrackingMode
import com.brightcue.teleprompter.speech.alignment.ScriptToken
import com.brightcue.teleprompter.speech.alignment.ScriptTokenizer
import com.brightcue.teleprompter.speech.alignment.TokenKind
import com.brightcue.teleprompter.speech.engine.EngineAvailability
import com.brightcue.teleprompter.speech.engine.SpeechEngineKind
import com.brightcue.teleprompter.speech.engine.SpeechEngineManager
import com.brightcue.teleprompter.ui.theme.BrightCueTheme
import com.brightcue.teleprompter.ui.theme.CueGold
import com.brightcue.teleprompter.ui.theme.CueGoldDim
import com.brightcue.teleprompter.ui.theme.HairlineBorder
import com.brightcue.teleprompter.ui.theme.HairlineBorderStrong
import com.brightcue.teleprompter.ui.theme.LiveEmerald
import com.brightcue.teleprompter.ui.theme.MutedSlate
import com.brightcue.teleprompter.ui.theme.ObsidianBg
import com.brightcue.teleprompter.ui.theme.ObsidianElevated
import com.brightcue.teleprompter.ui.theme.ObsidianGlass
import com.brightcue.teleprompter.ui.theme.SoftCoral
import com.brightcue.teleprompter.ui.theme.SoftCoralDim
import com.brightcue.teleprompter.ui.theme.SpokenSlate
import com.brightcue.teleprompter.ui.theme.WarmIvory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PrompterScreen(
    scriptId: String,
    scriptRepository: ScriptRepository,
    settingsRepository: SettingsRepository,
    speechEngineManager: SpeechEngineManager,
    hardwareRemoteController: HardwareRemoteController,
    onNavigateBack: () -> Unit
) {
    val vm: PrompterViewModel = viewModel(
        factory = PrompterViewModel.Factory(
            scriptId = scriptId,
            scriptRepository = scriptRepository,
            settingsRepository = settingsRepository,
            speechEngineManager = speechEngineManager
        )
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMicSettingsDialog by remember { mutableStateOf(false) }

    val smallestWidthDp = configuration.smallestScreenWidthDp
    val viewportMinSideDp = minOf(configuration.screenWidthDp, configuration.screenHeightDp).toFloat()
    val isTabletDevice = smallestWidthDp >= StageModeDefaults.TABLET_BREAKPOINT_DP ||
        viewportMinSideDp >= StageModeDefaults.TABLET_BREAKPOINT_DP
    val resolvedMode = StageModeDefaults.resolveMode(
        preferred = state.settings.stageMode,
        smallestWidthDp = smallestWidthDp,
        viewportMinSideDp = viewportMinSideDp
    )
    val latestResolvedMode by rememberUpdatedState(resolvedMode)
    val activeProfile = state.settings.profileFor(resolvedMode)
    val timerSnapshot = SpeechPacingCalculator.compute(
        elapsedSeconds = state.elapsedSeconds,
        totalWords = state.wordCount,
        currentWordIndex = state.currentWordIndex,
        progressFraction = state.progressFraction,
        configuredWpm = state.settings.scrollWpm,
        targetDurationMinutes = state.settings.targetDurationMinutes
    )

    // Activate volume-button & Bluetooth clicker interception only while prompter is visible
    DisposableEffect(hardwareRemoteController) {
        hardwareRemoteController.isPrompterActive = true
        onDispose {
            hardwareRemoteController.isPrompterActive = false
        }
    }

    // Pause active microphone/scroll when backgrounding or leaving (but preserve across rotation)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        val changingConfigs = (context as? Activity)?.isChangingConfigurations == true
        if (!changingConfigs) {
            vm.pausePlayback()
        }
    }

    // Keep screen awake while on the teleprompter stage
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startPlayback(latestResolvedMode)
        } else {
            val activity = context as? Activity
            val permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO
                )
            if (permanentlyDenied) {
                showMicSettingsDialog = true
            } else {
                coroutineScope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "Microphone permission denied. Switch to Timed Scroll?",
                        actionLabel = "Use Timed",
                        duration = SnackbarDuration.Long
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        vm.switchTrackingMode(TrackingMode.TIMED_SCROLL)
                        vm.startPlayback(latestResolvedMode)
                    }
                }
            }
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.clearStatusMessage()
    }

    LaunchedEffect(state.hudBannerMessage) {
        if (state.hudBannerMessage != null) {
            delay(1_200L)
            vm.clearHudBannerMessage()
        }
    }

    // Auto-hide floating HUD 3s after playback starts (when settings sheet isn't open)
    LaunchedEffect(state.isRunning, state.showControls, showSettingsSheet) {
        if (state.isRunning && state.showControls && !showSettingsSheet) {
            delay(3_000L)
            vm.setControlsVisible(false)
        }
    }

    // Gentle haptic nudge once when crossing into speech warning zone or overtime
    var lastAlertedState by remember(state.resetGeneration) { mutableStateOf(PacingAlertState.NORMAL) }
    LaunchedEffect(timerSnapshot.alertState, state.isRunning, state.resetGeneration) {
        if (!state.isRunning) {
            if (state.elapsedSeconds == 0) {
                lastAlertedState = PacingAlertState.NORMAL
            }
            return@LaunchedEffect
        }
        val currentAlert = timerSnapshot.alertState
        if (currentAlert != lastAlertedState &&
            (currentAlert == PacingAlertState.WARNING || currentAlert == PacingAlertState.OVERTIME)
        ) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        lastAlertedState = currentAlert
    }

    fun handlePlayPause() {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (state.isRunning || state.countdownRemaining != null) {
            vm.pausePlayback()
            return
        }
        if (state.settings.trackingMode == TrackingMode.VOICE_AI) {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                vm.startPlayback(latestResolvedMode)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            vm.startPlayback(latestResolvedMode)
        }
    }

    val latestHandlePlayPause by rememberUpdatedState(::handlePlayPause)
    val latestIsRunning by rememberUpdatedState(state.isRunning)
    val latestMode by rememberUpdatedState(state.settings.trackingMode)

    LaunchedEffect(hardwareRemoteController) {
        hardwareRemoteController.events.collect { action ->
            when (action) {
                RemoteAction.PLAY_PAUSE -> latestHandlePlayPause()
                RemoteAction.RESET -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.resetSession()
                }
                RemoteAction.VOLUME_UP -> {
                    if (latestIsRunning && latestMode == TrackingMode.TIMED_SCROLL) {
                        vm.nudgeScrollWpm(+10)
                    } else {
                        latestHandlePlayPause()
                    }
                }
                RemoteAction.VOLUME_DOWN -> {
                    if (latestIsRunning && latestMode == TrackingMode.TIMED_SCROLL) {
                        vm.nudgeScrollWpm(-10)
                    } else {
                        latestHandlePlayPause()
                    }
                }
            }
        }
    }

    PrompterScreenContent(
        state = state,
        resolvedMode = resolvedMode,
        activeProfile = activeProfile,
        timerSnapshot = timerSnapshot,
        snackbarHostState = snackbarHostState,
        onNavigateBack = {
            vm.pausePlayback()
            onNavigateBack()
        },
        onToggleControls = vm::toggleControlsVisibility,
        onPlayPause = ::handlePlayPause,
        onReset = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            vm.resetSession()
        },
        onSwitchMode = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val next = if (state.settings.trackingMode == TrackingMode.VOICE_AI) {
                TrackingMode.TIMED_SCROLL
            } else {
                TrackingMode.VOICE_AI
            }
            if (next == TrackingMode.VOICE_AI && state.isRunning) {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasMic) {
                    vm.pausePlayback()
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    return@PrompterScreenContent
                }
            }
            vm.switchTrackingMode(next)
        },
        onSelectStageMode = { mode ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            vm.updateStageMode(mode, showBanner = true)
        },
        onToggleMirror = { vm.toggleMirror(resolvedMode) },
        onNudgeFontSize = { delta ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            vm.nudgeFontSize(resolvedMode, delta)
        },
        onCycleTargetDuration = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            vm.cycleTargetDuration()
        },
        onOpenSettings = { showSettingsSheet = true },
        onManualWordAnchor = vm::onManualWordAnchor,
        onTimedScrollSync = vm::onTimedScrollSync
    )

    if (showSettingsSheet) {
        PrompterSettingsSheet(
            settings = state.settings,
            resolvedMode = resolvedMode,
            isTabletDevice = isTabletDevice,
            engineAvailability = state.engineAvailability,
            onStageModeChange = { vm.updateStageMode(it) },
            onTargetDurationChange = vm::updateTargetDurationMinutes,
            onFontSizeChange = { vm.updateFontSize(resolvedMode, it) },
            onLineHeightChange = { vm.updateLineHeight(resolvedMode, it) },
            onHorizontalMarginChange = { vm.updateHorizontalMargin(resolvedMode, it) },
            onScrollWpmChange = vm::updateScrollWpm,
            onEyeLineChange = { vm.updateEyeLineFraction(resolvedMode, it) },
            onCountdownChange = { vm.updateCountdownSeconds(resolvedMode, it) },
            onUseSerifChange = vm::updateUseSerifFont,
            onMirrorChange = { vm.updateMirrorHorizontal(resolvedMode, it) },
            onResetModeDefaults = { vm.resetModeDefaults(resolvedMode) },
            onDownloadAi = vm::downloadAiModel,
            onRefreshAi = vm::refreshAiAvailability,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showMicSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showMicSettingsDialog = false },
            containerColor = ObsidianElevated,
            titleContentColor = WarmIvory,
            textContentColor = MutedSlate,
            title = { Text("Microphone Access Needed") },
            text = {
                Text(
                    "Voice AI tracking needs Microphone permission in Android Settings, or you can switch straight to Timed Scroll."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMicSettingsDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CueGold,
                        contentColor = ObsidianBg
                    )
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMicSettingsDialog = false
                        vm.switchTrackingMode(TrackingMode.TIMED_SCROLL)
                        vm.startPlayback(latestResolvedMode)
                    }
                ) {
                    Text("Use Timed Mode", color = CueGold)
                }
            }
        )
    }
}

@Composable
fun PrompterScreenContent(
    state: PrompterUiState,
    resolvedMode: StageMode,
    activeProfile: ModeStageProfile,
    timerSnapshot: SpeechTimerSnapshot,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onToggleControls: () -> Unit,
    onPlayPause: () -> Unit,
    onReset: () -> Unit,
    onSwitchMode: () -> Unit,
    onSelectStageMode: (StageMode) -> Unit,
    onToggleMirror: () -> Unit,
    onNudgeFontSize: (Float) -> Unit,
    onCycleTargetDuration: () -> Unit,
    onOpenSettings: () -> Unit,
    onManualWordAnchor: (Int) -> Unit,
    onTimedScrollSync: (wordIndex: Int, progressFraction: Float, reachedEnd: Boolean) -> Unit
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var showRemainingInCompact by remember { mutableStateOf(false) }

    // Track ONLY genuine touch drags via DragInteraction so programmatic scroll never triggers re-anchor
    var isUserDragging by remember { mutableStateOf(false) }
    var pendingManualReanchor by remember { mutableStateOf(false) }

    val lineHeightPx = with(density) {
        (activeProfile.fontSizeSp * activeProfile.lineHeightMultiplier).sp.toPx()
    }

    val styledScript = remember(
        state.scriptBody,
        state.tokens,
        state.currentWordIndex,
        activeProfile.fontSizeSp
    ) {
        buildStyledScript(
            body = state.scriptBody,
            tokens = state.tokens,
            currentWordIndex = state.currentWordIndex,
            fontSizeSp = activeProfile.fontSizeSp
        )
    }

    val latestLayout by rememberUpdatedState(textLayoutResult)
    val latestStyledScript by rememberUpdatedState(styledScript)
    val latestLineHeightPx by rememberUpdatedState(lineHeightPx)
    val latestWpm by rememberUpdatedState(state.settings.scrollWpm)
    val latestWordCount by rememberUpdatedState(state.wordCount)
    val latestWordIdx by rememberUpdatedState(state.currentWordIndex)
    val latestIsAtPauseCue by rememberUpdatedState(state.isAtPauseCue)
    val latestVoiceActivityMs by rememberUpdatedState(state.lastVoiceActivityMs)
    val latestDragging by rememberUpdatedState(isUserDragging)
    val latestPendingReanchor by rememberUpdatedState(pendingManualReanchor)
    val latestManualAnchor by rememberUpdatedState(onManualWordAnchor)
    val latestTimedSync by rememberUpdatedState(onTimedScrollSync)

    LaunchedEffect(scrollState) {
        scrollState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDragging = true
                    pendingManualReanchor = true
                }

                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    isUserDragging = false
                }
            }
        }
    }

    // Snap anchor only after a real touch drag + optional fling settles
    LaunchedEffect(scrollState) {
        snapshotFlow { isUserDragging || scrollState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { moving ->
                if (!moving && pendingManualReanchor) {
                    val layout = latestLayout
                    val offsets = latestStyledScript.wordRenderedStartOffsets
                    if (layout != null && offsets.isNotEmpty()) {
                        val anchoredWord = if (scrollState.value <= 2) {
                            -1
                        } else {
                            val eyeLineTextY = (scrollState.value + latestLineHeightPx / 2f).coerceAtLeast(0f)
                            val line = layout.getLineForVerticalPosition(eyeLineTextY)
                            val lineStart = layout.getLineStart(line)
                            PrompterScrollMath.findFirstWordAtOrAfterOffset(offsets, lineStart)
                        }
                        latestManualAnchor(anchoredWord)
                    }
                    pendingManualReanchor = false
                }
            }
    }

    // Continuous 60/120fps pixel-smooth Timed Scroll driver
    LaunchedEffect(state.isRunning, state.settings.trackingMode) {
        if (!state.isRunning || state.settings.trackingMode != TrackingMode.TIMED_SCROLL) {
            return@LaunchedEffect
        }

        var scrollPosFloat = scrollState.value.toFloat()
        var lastFrameNanos = 0L
        var lastSyncedWord = -2
        var lastSyncTimeMs = 0L

        while (isActive) {
            val frameNanos = withFrameNanos { it }
            if (lastFrameNanos == 0L) {
                lastFrameNanos = frameNanos
                scrollPosFloat = scrollState.value.toFloat()
                continue
            }
            val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = frameNanos

            if (latestDragging || latestPendingReanchor) {
                scrollPosFloat = scrollState.value.toFloat()
                continue
            }

            val layout = latestLayout ?: continue
            val offsets = latestStyledScript.wordRenderedStartOffsets
            if (offsets.isEmpty() || layout.lineCount == 0) continue

            val maxScrollPx = scrollState.maxValue.toFloat()
            val lastLine = (layout.lineCount - 1).coerceAtLeast(0)
            val endScrollPx = PrompterScrollMath.scrollTargetForLine(
                lineTop = layout.getLineTop(lastLine),
                lineBottom = layout.getLineBottom(lastLine),
                lineHeightPx = latestLineHeightPx,
                maxScrollPx = maxScrollPx
            )

            val eyeLineTextY = (scrollPosFloat + latestLineHeightPx / 2f).coerceAtLeast(0f)
            val currentLine = layout.getLineForVerticalPosition(eyeLineTextY)
            val lineStart = layout.getLineStart(currentLine)
            val lineEnd = layout.getLineEnd(currentLine, visibleEnd = true)

            val onCueLine = latestStyledScript.cueRenderedOffsets.any { it in lineStart..lineEnd }
            val pxPerSec = PrompterScrollMath.timedPixelsPerSecond(
                totalTextHeightPx = layout.size.height.toFloat(),
                lineHeightPx = latestLineHeightPx,
                wordCount = latestWordCount,
                wpm = latestWpm,
                onCueLine = onCueLine
            )

            scrollPosFloat = (scrollPosFloat + pxPerSec * dt).coerceIn(0f, endScrollPx.coerceAtLeast(0f))
            val rounded = scrollPosFloat.roundToInt().coerceIn(0, scrollState.maxValue)
            if (rounded != scrollState.value) {
                scrollState.scrollTo(rounded)
            }

            val reachedEnd = endScrollPx > 0f && scrollPosFloat >= endScrollPx - 1f
            val firstWord = PrompterScrollMath.findFirstWordAtOrAfterOffset(offsets, lineStart)
            val lastWord = PrompterScrollMath.findWordIndexAtOffset(
                offsets,
                (lineEnd - 1).coerceAtLeast(lineStart)
            )
            val lineTop = layout.getLineTop(currentLine)
            val lineBottom = layout.getLineBottom(currentLine)
            val lineSpan = (lineBottom - lineTop).coerceAtLeast(1f)
            val lineFrac = ((eyeLineTextY - lineTop) / lineSpan).coerceIn(0f, 1f)
            val interpolatedWord = if (reachedEnd) {
                offsets.lastIndex
            } else {
                val loWord = firstWord.coerceIn(0, offsets.lastIndex)
                val hiWord = lastWord.coerceIn(loWord, offsets.lastIndex)
                (loWord + ((hiWord - loWord) * lineFrac).roundToInt()).coerceIn(0, offsets.lastIndex)
            }

            val progress = if (endScrollPx > 0f) {
                (scrollPosFloat / endScrollPx).coerceIn(0f, 1f)
            } else {
                1f
            }

            val nowMs = frameNanos / 1_000_000L
            if (reachedEnd || (interpolatedWord != lastSyncedWord && nowMs - lastSyncTimeMs >= 90L)) {
                lastSyncedWord = interpolatedWord
                lastSyncTimeMs = nowMs
                latestTimedSync(interpolatedWord, progress, reachedEnd)
                if (reachedEnd) break
            }
        }
    }

    // Active Voice AI driver: snappy damped tracking + bounded voice lead + slow calm glide across [PAUSE] cues
    LaunchedEffect(state.isRunning, state.settings.trackingMode) {
        if (!state.isRunning || state.settings.trackingMode != TrackingMode.VOICE_AI) {
            return@LaunchedEffect
        }

        var pos = scrollState.value.toFloat()
        var lastFrameNanos = 0L

        while (isActive) {
            val frameNanos = withFrameNanos { it }
            if (lastFrameNanos == 0L) {
                lastFrameNanos = frameNanos
                pos = scrollState.value.toFloat()
                continue
            }
            val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = frameNanos

            if (latestDragging || latestPendingReanchor) {
                pos = scrollState.value.toFloat()
                continue
            }

            val layout = latestLayout ?: continue
            val offsets = latestStyledScript.wordRenderedStartOffsets
            val textLen = latestStyledScript.annotatedText.length
            val maxScroll = scrollState.maxValue.toFloat()
            val wordIdx = latestWordIdx

            val anchorTargetY = computeWordTargetY(
                layout = layout,
                wordOffsets = offsets,
                textLen = textLen,
                wordIndex = wordIdx,
                lineHeightPx = latestLineHeightPx,
                maxScrollPx = maxScroll
            )

            if (latestIsAtPauseCue && wordIdx >= 0 && wordIdx + 1 < offsets.size) {
                val nextOffset = offsets[wordIdx + 1].coerceIn(0, (textLen - 1).coerceAtLeast(0))
                val nextLine = layout.getLineForOffset(nextOffset)
                val nextWordTargetY = PrompterScrollMath.scrollTargetForLine(
                    lineTop = layout.getLineTop(nextLine),
                    lineBottom = layout.getLineBottom(nextLine),
                    lineHeightPx = latestLineHeightPx,
                    maxScrollPx = maxScroll
                )
                if (pos < nextWordTargetY - 0.5f) {
                    val creepSpeed = PrompterScrollMath.pauseCreepPixelsPerSecond(latestLineHeightPx)
                    pos = (pos + creepSpeed * dt).coerceAtMost(nextWordTargetY)
                }
            } else {
                val diff = anchorTargetY - pos
                if (diff > 0.75f || pos > anchorTargetY + latestLineHeightPx * 0.9f) {
                    pos = PrompterScrollMath.dampedStep(pos, anchorTargetY, dt, speed = 13.5f)
                } else {
                    val nowMs = System.currentTimeMillis()
                    if (wordIdx >= 0 && nowMs - latestVoiceActivityMs <= 450L) {
                        val leadCap = minOf(maxScroll, anchorTargetY + latestLineHeightPx * 0.85f)
                        if (pos < leadCap) {
                            val leadSpeed = PrompterScrollMath.voiceActivityLeadPixelsPerSecond(
                                totalTextHeightPx = layout.size.height.toFloat(),
                                lineHeightPx = latestLineHeightPx,
                                wordCount = latestWordCount,
                                wpm = latestWpm
                            )
                            pos = (pos + leadSpeed * dt).coerceAtMost(leadCap)
                        }
                    }
                }
            }

            val rounded = pos.roundToInt().coerceIn(0, scrollState.maxValue)
            if (rounded != scrollState.value) {
                scrollState.scrollTo(rounded)
            }
        }
    }

    // Idle / paused target chaser for Reset, manual drag settle, mode switch, and typography changes
    LaunchedEffect(
        state.currentWordIndex,
        state.resetGeneration,
        textLayoutResult,
        resolvedMode,
        activeProfile.fontSizeSp,
        activeProfile.lineHeightMultiplier,
        activeProfile.horizontalMarginDp,
        activeProfile.eyeLineFraction,
        isUserDragging,
        pendingManualReanchor,
        state.isRunning,
        state.settings.trackingMode
    ) {
        if (isUserDragging || pendingManualReanchor || state.isRunning) return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect

        val targetY = computeWordTargetY(
            layout = layout,
            wordOffsets = styledScript.wordRenderedStartOffsets,
            textLen = styledScript.annotatedText.length,
            wordIndex = state.currentWordIndex,
            lineHeightPx = lineHeightPx,
            maxScrollPx = scrollState.maxValue.toFloat()
        )

        var pos = scrollState.value.toFloat()
        var lastNanos = 0L
        while (isActive && abs(targetY - pos) >= 0.75f) {
            val now = withFrameNanos { it }
            if (lastNanos == 0L) {
                lastNanos = now
                continue
            }
            val dt = (now - lastNanos) / 1_000_000_000f
            lastNanos = now
            pos = PrompterScrollMath.dampedStep(pos, targetY, dt)
            val rounded = pos.roundToInt().coerceIn(0, scrollState.maxValue)
            if (rounded != scrollState.value) {
                scrollState.scrollTo(rounded)
            }
        }
        val finalRounded = targetY.roundToInt().coerceIn(0, scrollState.maxValue)
        if (finalRounded != scrollState.value) {
            scrollState.scrollTo(finalRounded)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onToggleControls() })
                }
        ) {
            val isCompactHeight = maxHeight < 500.dp
            val isWideViewport = maxWidth >= 600.dp
            val maxReadingWidth = StageModeDefaults.maxReadingWidthDp(resolvedMode).dp
            val viewportHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val eyeLineY = viewportHeightPx * activeProfile.eyeLineFraction
            val bandHeightPx = (lineHeightPx * 1.30f).coerceAtLeast(1f)

            // Align line 0's vertical center directly onto eyeLineY at scroll = 0
            val topSpacerPx = (eyeLineY - lineHeightPx / 2f).coerceAtLeast(0f)
            val bottomSpacerPx = (viewportHeightPx - eyeLineY + lineHeightPx)
                .coerceAtLeast(viewportHeightPx * 0.6f)
            val topSpacerDp = with(density) { topSpacerPx.toDp() }
            val bottomSpacerDp = with(density) { bottomSpacerPx.toDp() }

            // Subtle Focus-Zone Reading Guide behind text
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, (eyeLineY - bandHeightPx / 2f).roundToInt()) }
                    .height(with(density) { bandHeightPx.toDp() })
                    .background(CueGoldDim.copy(alpha = 0.14f))
            )

            // Main scrollable script column centered cleanly for wide tablets/foldables
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxSize()
                    .widthIn(max = maxReadingWidth)
                    .verticalScroll(scrollState)
                    .padding(horizontal = activeProfile.horizontalMarginDp.dp)
                    .graphicsLayer {
                        scaleX = if (activeProfile.mirrorHorizontal) -1f else 1f
                    }
            ) {
                Spacer(modifier = Modifier.height(topSpacerDp))
                Text(
                    text = styledScript.annotatedText,
                    style = TextStyle(
                        fontFamily = if (state.settings.useSerifFont) FontFamily.Serif else FontFamily.SansSerif,
                        fontSize = activeProfile.fontSizeSp.sp,
                        lineHeight = (activeProfile.fontSizeSp * activeProfile.lineHeightMultiplier).sp,
                        // Constant Medium weight prevents line-wrap reflow when words highlight
                        fontWeight = FontWeight.Medium,
                        color = WarmIvory
                    ),
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(bottomSpacerDp))
            }

            // Cue Gold side tick markers aligned to the reading column edges
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .widthIn(max = maxReadingWidth)
                    .offset { IntOffset(0, (eyeLineY - with(density) { 1.25.dp.toPx() }).roundToInt()) }
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(CueGold.copy(alpha = 0.85f))
                )
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(CueGold.copy(alpha = 0.85f))
                )
            }

            // Top and bottom soft edge vignettes (solid behind HUD/dock, fading cleanly into stage)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompactHeight) 96.dp else 132.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to ObsidianBg,
                            0.55f to ObsidianBg.copy(alpha = 0.88f),
                            1.0f to Color.Transparent
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompactHeight) 96.dp else 136.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to ObsidianBg.copy(alpha = 0.85f),
                            1.0f to ObsidianBg
                        )
                    )
            )

            // Top progress hairline
            val animatedProgress by animateFloatAsState(
                targetValue = state.progressFraction,
                animationSpec = tween(180),
                label = "progress"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .align(Alignment.TopStart)
                    .background(HairlineBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(2.5.dp)
                        .background(CueGold)
                )
            }

            // Mode-tailored Top HUD
            PrompterTopHud(
                resolvedMode = resolvedMode,
                isWideViewport = isWideViewport,
                timerSnapshot = timerSnapshot,
                showRemainingInCompact = showRemainingInCompact,
                trackingMode = state.settings.trackingMode,
                isRunning = state.isRunning,
                isAtPauseCue = state.isAtPauseCue,
                activeEngineKind = state.activeEngineKind,
                availability = state.engineAvailability,
                audioLevel = state.audioLevel,
                dimmed = state.isRunning && !state.showControls,
                compact = isCompactHeight,
                onToggleTimerDisplay = { showRemainingInCompact = !showRemainingInCompact },
                onNavigateBack = onNavigateBack,
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            )

            // Transient speed / status HUD pill
            AnimatedVisibility(
                visible = state.hudBannerMessage != null,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (isCompactHeight) 52.dp else 64.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, CueGold.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = state.hudBannerMessage.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = CueGold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Countdown Overlay
            val countdown = state.countdownRemaining
            if (countdown != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg.copy(alpha = 0.70f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = countdown.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 84.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = CueGold
                    )
                }
            }

            // Floating Glassmorphic Bottom Control Dock + concise idle hint
            AnimatedVisibility(
                visible = state.showControls || !state.isRunning,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        horizontal = 16.dp,
                        vertical = if (isCompactHeight) 8.dp else 16.dp
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!state.isRunning && state.currentWordIndex < 0 && state.countdownRemaining == null) {
                        Surface(
                            shape = CircleShape,
                            color = ObsidianGlass,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            val modeTag = if (state.settings.stageMode == StageMode.AUTO) {
                                "${resolvedMode.displayName} (Auto)"
                            } else {
                                resolvedMode.displayName
                            }
                            Text(
                                text = if (state.settings.trackingMode == TrackingMode.VOICE_AI) {
                                    "$modeTag · Press Play & speak to follow your voice"
                                } else {
                                    "$modeTag · Auto-scroll at ${state.settings.scrollWpm} WPM"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSlate,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    StageModeStrip(
                        selectedPreference = state.settings.stageMode,
                        resolvedMode = resolvedMode,
                        onSelectMode = onSelectStageMode
                    )

                    PrompterControlDock(
                        resolvedMode = resolvedMode,
                        isWideViewport = isWideViewport,
                        isRunning = state.isRunning || state.countdownRemaining != null,
                        trackingMode = state.settings.trackingMode,
                        mirrorEnabled = activeProfile.mirrorHorizontal,
                        targetDurationMinutes = state.settings.targetDurationMinutes,
                        onReset = onReset,
                        onSwitchMode = onSwitchMode,
                        onPlayPause = onPlayPause,
                        onToggleMirror = onToggleMirror,
                        onNudgeFontSize = onNudgeFontSize,
                        onCycleTargetDuration = onCycleTargetDuration,
                        onOpenSettings = onOpenSettings
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 92.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = ObsidianElevated,
                contentColor = WarmIvory,
                actionColor = CueGold,
                shape = RoundedCornerShape(14.dp)
            )
        }
    }
}

@Composable
private fun PrompterTopHud(
    resolvedMode: StageMode,
    isWideViewport: Boolean,
    timerSnapshot: SpeechTimerSnapshot,
    showRemainingInCompact: Boolean,
    trackingMode: TrackingMode,
    isRunning: Boolean,
    isAtPauseCue: Boolean,
    activeEngineKind: SpeechEngineKind?,
    availability: EngineAvailability,
    audioLevel: Float,
    dimmed: Boolean,
    compact: Boolean,
    onToggleTimerDisplay: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val targetAlpha = when {
        !dimmed -> 1f
        resolvedMode == StageMode.LECTERN -> 0.78f
        else -> 0.45f
    }
    val hudAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(250),
        label = "hudAlpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = if (compact) 6.dp else 12.dp)
            .graphicsLayer { alpha = hudAlpha },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onNavigateBack,
            shape = CircleShape,
            color = ObsidianGlass,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit prompter",
                    tint = WarmIvory,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        LiveEnginePill(
            trackingMode = trackingMode,
            isRunning = isRunning,
            isAtPauseCue = isAtPauseCue,
            activeEngineKind = activeEngineKind,
            availability = availability,
            audioLevel = audioLevel,
            onClick = onOpenSettings
        )

        Spacer(modifier = Modifier.weight(1f))

        SpeechTimerHudPill(
            resolvedMode = resolvedMode,
            isWideViewport = isWideViewport,
            compact = compact,
            isRunning = isRunning,
            timerSnapshot = timerSnapshot,
            showRemainingInCompact = showRemainingInCompact,
            onClick = onToggleTimerDisplay
        )
    }
}

@Composable
private fun SpeechTimerHudPill(
    resolvedMode: StageMode,
    isWideViewport: Boolean,
    compact: Boolean,
    isRunning: Boolean,
    timerSnapshot: SpeechTimerSnapshot,
    showRemainingInCompact: Boolean,
    onClick: () -> Unit
) {
    val borderColor = when (timerSnapshot.alertState) {
        PacingAlertState.OVERTIME -> SoftCoral.copy(alpha = 0.75f)
        PacingAlertState.WARNING -> CueGold.copy(alpha = 0.75f)
        PacingAlertState.NORMAL -> HairlineBorder
    }
    val containerColor = when (timerSnapshot.alertState) {
        PacingAlertState.OVERTIME -> SoftCoralDim
        PacingAlertState.WARNING -> CueGoldDim
        PacingAlertState.NORMAL -> ObsidianGlass
    }
    val accentColor = when (timerSnapshot.alertState) {
        PacingAlertState.OVERTIME -> SoftCoral
        PacingAlertState.WARNING -> CueGold
        PacingAlertState.NORMAL -> WarmIvory
    }

    val showExpandedLecternCapsule = resolvedMode == StageMode.LECTERN && (isWideViewport || !compact)
    val elapsedText = SpeechPacingCalculator.formatClock(timerSnapshot.elapsedSeconds)

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        if (showExpandedLecternCapsule) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = elapsedText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(14.dp)
                        .background(HairlineBorderStrong)
                )
                val secondaryText = if (timerSnapshot.targetRemainingSeconds != null) {
                    SpeechPacingCalculator.formatRemainingShort(timerSnapshot.targetRemainingSeconds)
                } else {
                    SpeechPacingCalculator.formatRemainingShort(timerSnapshot.estimatedRemainingSeconds)
                }
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (timerSnapshot.alertState == PacingAlertState.NORMAL) MutedSlate else accentColor
                )
                if (timerSnapshot.targetDurationSeconds > 0 && isRunning) {
                    val paceInfo = when {
                        timerSnapshot.alertState == PacingAlertState.OVERTIME -> "Overtime" to SoftCoral
                        timerSnapshot.paceDelta == PaceDelta.BEHIND -> "Pick up pace" to CueGold
                        timerSnapshot.paceDelta == PaceDelta.AHEAD -> "Ahead" to WarmIvory
                        timerSnapshot.paceDelta == PaceDelta.ON_PACE -> "On pace" to LiveEmerald
                        else -> null
                    }
                    if (paceInfo != null) {
                        Text(
                            text = "· ${paceInfo.first}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = paceInfo.second
                        )
                    }
                }
            }
        } else {
            val compactText = when {
                timerSnapshot.targetRemainingSeconds != null -> {
                    if (showRemainingInCompact) {
                        SpeechPacingCalculator.formatRemainingShort(timerSnapshot.targetRemainingSeconds)
                    } else {
                        "$elapsedText / ${SpeechPacingCalculator.formatClock(timerSnapshot.targetDurationSeconds)}"
                    }
                }
                showRemainingInCompact -> {
                    SpeechPacingCalculator.formatRemainingShort(timerSnapshot.estimatedRemainingSeconds)
                }
                !compact -> {
                    "$elapsedText · ${SpeechPacingCalculator.formatClock(timerSnapshot.estimatedRemainingSeconds)} left"
                }
                else -> elapsedText
            }
            Text(
                text = compactText,
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun LiveEnginePill(
    trackingMode: TrackingMode,
    isRunning: Boolean,
    isAtPauseCue: Boolean,
    activeEngineKind: SpeechEngineKind?,
    availability: EngineAvailability,
    audioLevel: Float,
    onClick: () -> Unit
) {
    val isPauseGliding = trackingMode == TrackingMode.VOICE_AI && isRunning && isAtPauseCue

    val label = when {
        isPauseGliding -> "Pause · gliding"
        trackingMode == TrackingMode.TIMED_SCROLL -> "Timed"
        activeEngineKind != null -> activeEngineKind.badgeLabel
        availability is EngineAvailability.Ready -> availability.kind.badgeLabel
        availability is EngineAvailability.Downloadable -> "Download AI"
        availability is EngineAvailability.Downloading -> "Downloading..."
        else -> "Voice AI"
    }

    val accentColor = when {
        isPauseGliding -> CueGold
        trackingMode == TrackingMode.TIMED_SCROLL -> CueGold
        isRunning -> LiveEmerald
        else -> MutedSlate
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ObsidianGlass,
        border = BorderStroke(1.dp, if (isPauseGliding) CueGold.copy(alpha = 0.45f) else HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (trackingMode == TrackingMode.VOICE_AI && isRunning) {
                VoicePulseBars(level = audioLevel, color = if (isPauseGliding) CueGold else LiveEmerald)
            } else {
                Icon(
                    imageVector = if (trackingMode == TrackingMode.VOICE_AI) {
                        Icons.Rounded.AutoAwesome
                    } else {
                        Icons.Rounded.Speed
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isPauseGliding) CueGold else WarmIvory
            )
        }
    }
}

@Composable
private fun VoicePulseBars(level: Float, color: Color) {
    val multipliers = listOf(0.55f, 0.9f, 1.0f, 0.8f, 0.5f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(14.dp)
    ) {
        multipliers.forEach { weight ->
            val targetHeight = (4f + (level.coerceIn(0f, 1f) * 10f * weight)).coerceIn(4f, 14f)
            val animatedHeight by animateFloatAsState(
                targetValue = targetHeight,
                animationSpec = tween(90),
                label = "bar"
            )
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(animatedHeight.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun StageModeStrip(
    selectedPreference: StageMode,
    resolvedMode: StageMode,
    onSelectMode: (StageMode) -> Unit
) {
    val deviceModes = listOf(StageMode.HANDHELD, StageMode.LECTERN, StageMode.CAMERA_RIG)
    Surface(
        shape = CircleShape,
        color = ObsidianGlass,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            deviceModes.forEach { mode ->
                val isActive = resolvedMode == mode
                val isAutoActive = selectedPreference == StageMode.AUTO && isActive
                val icon = when (mode) {
                    StageMode.HANDHELD, StageMode.AUTO -> Icons.Rounded.Smartphone
                    StageMode.LECTERN -> Icons.Rounded.TabletMac
                    StageMode.CAMERA_RIG -> Icons.Rounded.Videocam
                }
                Surface(
                    onClick = { onSelectMode(mode) },
                    shape = CircleShape,
                    color = if (isActive) CueGoldDim else Color.Transparent,
                    border = if (isActive) BorderStroke(1.dp, CueGold.copy(alpha = 0.55f)) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.displayName,
                            tint = if (isActive) CueGold else MutedSlate,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isAutoActive) "${mode.shortLabel} · Auto" else mode.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isActive) CueGold else MutedSlate,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrompterControlDock(
    resolvedMode: StageMode,
    isWideViewport: Boolean,
    isRunning: Boolean,
    trackingMode: TrackingMode,
    mirrorEnabled: Boolean,
    targetDurationMinutes: Int,
    onReset: () -> Unit,
    onSwitchMode: () -> Unit,
    onPlayPause: () -> Unit,
    onToggleMirror: () -> Unit,
    onNudgeFontSize: (Float) -> Unit,
    onCycleTargetDuration: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isLecternWide = resolvedMode == StageMode.LECTERN && isWideViewport
    val playSize = if (isLecternWide) 62.dp else 54.dp

    Surface(
        shape = RoundedCornerShape(30.dp),
        color = ObsidianGlass,
        border = BorderStroke(1.dp, HairlineBorderStrong),
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (isLecternWide) 14.dp else 10.dp,
                vertical = 7.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isLecternWide) 6.dp else 4.dp)
        ) {
            DockActionButton(
                icon = Icons.Rounded.Replay,
                label = "Reset",
                tint = WarmIvory,
                onClick = onReset
            )

            if (isLecternWide) {
                DockActionButton(
                    icon = Icons.Rounded.TextDecrease,
                    label = "A-",
                    tint = WarmIvory,
                    onClick = { onNudgeFontSize(-4f) }
                )
            }

            DockActionButton(
                icon = if (trackingMode == TrackingMode.VOICE_AI) {
                    Icons.Rounded.Mic
                } else {
                    Icons.Rounded.Speed
                },
                label = if (trackingMode == TrackingMode.VOICE_AI) "Voice" else "Timed",
                tint = if (trackingMode == TrackingMode.VOICE_AI) LiveEmerald else CueGold,
                highlighted = true,
                onClick = onSwitchMode
            )

            Surface(
                onClick = onPlayPause,
                shape = CircleShape,
                color = CueGold,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(playSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isRunning) "Pause" else "Start",
                        tint = ObsidianBg,
                        modifier = Modifier.size(if (isLecternWide) 32.dp else 28.dp)
                    )
                }
            }

            if (resolvedMode == StageMode.CAMERA_RIG) {
                DockActionButton(
                    icon = Icons.Rounded.Flip,
                    label = "Mirror",
                    tint = if (mirrorEnabled) CueGold else MutedSlate,
                    onClick = onToggleMirror
                )
            } else {
                DockActionButton(
                    icon = Icons.Rounded.Timer,
                    label = if (targetDurationMinutes == 0) "Goal" else "${targetDurationMinutes}m",
                    tint = if (targetDurationMinutes > 0) CueGold else MutedSlate,
                    onClick = onCycleTargetDuration
                )
            }

            if (isLecternWide) {
                DockActionButton(
                    icon = Icons.Rounded.TextIncrease,
                    label = "A+",
                    tint = WarmIvory,
                    onClick = { onNudgeFontSize(+4f) }
                )
            }

            DockActionButton(
                icon = Icons.Rounded.Tune,
                label = "Style",
                tint = WarmIvory,
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun DockActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) ObsidianElevated else Color.Transparent,
        border = if (highlighted) BorderStroke(1.dp, HairlineBorder) else null
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (tint == MutedSlate) MutedSlate else WarmIvory,
                maxLines = 1
            )
        }
    }
}

private fun computeWordTargetY(
    layout: TextLayoutResult,
    wordOffsets: IntArray,
    textLen: Int,
    wordIndex: Int,
    lineHeightPx: Float,
    maxScrollPx: Float
): Float {
    if (wordIndex < 0 || wordOffsets.isEmpty() || layout.lineCount == 0) return 0f
    val idx = wordIndex.coerceIn(0, wordOffsets.lastIndex)
    val renderedOffset = wordOffsets[idx].coerceIn(0, (textLen - 1).coerceAtLeast(0))
    val line = layout.getLineForOffset(renderedOffset)
    val currentLineTarget = PrompterScrollMath.scrollTargetForLine(
        lineTop = layout.getLineTop(line),
        lineBottom = layout.getLineBottom(line),
        lineHeightPx = lineHeightPx,
        maxScrollPx = maxScrollPx
    )
    if (line + 1 >= layout.lineCount) return currentLineTarget
    val nextLineTarget = PrompterScrollMath.scrollTargetForLine(
        lineTop = layout.getLineTop(line + 1),
        lineBottom = layout.getLineBottom(line + 1),
        lineHeightPx = lineHeightPx,
        maxScrollPx = maxScrollPx
    )
    val lineStart = layout.getLineStart(line)
    val lineEnd = layout.getLineEnd(line, visibleEnd = true)
    val firstWord = PrompterScrollMath.findFirstWordAtOrAfterOffset(wordOffsets, lineStart)
    val lastWord = PrompterScrollMath.findWordIndexAtOffset(
        wordOffsets,
        (lineEnd - 1).coerceAtLeast(lineStart)
    )
    return PrompterScrollMath.blendSubLineTarget(
        currentLineTarget = currentLineTarget,
        nextLineTarget = nextLineTarget,
        wordIndex = idx,
        firstWordOnLine = firstWord,
        lastWordOnLine = lastWord
    )
}

private data class StyledScriptResult(
    val annotatedText: AnnotatedString,
    val wordRenderedStartOffsets: IntArray,
    val cueRenderedOffsets: IntArray
)

private fun buildStyledScript(
    body: String,
    tokens: List<ScriptToken>,
    currentWordIndex: Int,
    fontSizeSp: Float
): StyledScriptResult {
    val wordCount = tokens.count { it.kind == TokenKind.WORD }
    val offsets = IntArray(wordCount)
    val cueOffsets = mutableListOf<Int>()
    var cursor = 0

    val annotated = buildAnnotatedString {
        for (token in tokens) {
            if (token.startChar > cursor) {
                val gap = body.substring(cursor, token.startChar)
                val gapColor = if (currentWordIndex >= 0 && token.wordIndex in 0 until currentWordIndex) {
                    SpokenSlate
                } else {
                    WarmIvory
                }
                pushStyle(SpanStyle(color = gapColor))
                append(gap)
                pop()
            }

            when (token.kind) {
                TokenKind.CUE -> {
                    cueOffsets += length
                    val cueDisplay = "· ${token.normalized} ·"
                    pushStyle(
                        SpanStyle(
                            color = CueGold.copy(alpha = 0.92f),
                            fontSize = (fontSizeSp * 0.44f).coerceAtLeast(13f).sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 2.sp
                        )
                    )
                    append(cueDisplay)
                    pop()
                }

                TokenKind.WORD -> {
                    val startInRendered = length
                    if (token.wordIndex in offsets.indices) {
                        offsets[token.wordIndex] = startInRendered
                    }
                    // Never change fontWeight here so active word highlight never triggers line-wrap reflow
                    val style = when {
                        currentWordIndex >= 0 && token.wordIndex < currentWordIndex -> {
                            SpanStyle(color = SpokenSlate)
                        }

                        token.wordIndex == currentWordIndex -> {
                            SpanStyle(
                                color = WarmIvory,
                                background = CueGoldDim
                            )
                        }

                        else -> {
                            SpanStyle(color = WarmIvory)
                        }
                    }
                    pushStyle(style)
                    append(token.rawText)
                    pop()
                }
            }
            cursor = token.endChar
        }
        if (cursor < body.length) {
            append(body.substring(cursor))
        }
    }

    return StyledScriptResult(
        annotatedText = annotated,
        wordRenderedStartOffsets = offsets,
        cueRenderedOffsets = cueOffsets.toIntArray()
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun PrompterScreenPreview() {
    val sampleBody = "Good morning, everyone, and thank you for being here today.\n\n[PAUSE]\n\nBrightCue listens on-device and follows your natural voice."
    val tokens = ScriptTokenizer.tokenize(sampleBody)
    val wordCount = tokens.count { it.kind == TokenKind.WORD }
    BrightCueTheme {
        PrompterScreenContent(
            state = PrompterUiState(
                scriptTitle = "Keynote Opening",
                scriptBody = sampleBody,
                tokens = tokens,
                wordCount = wordCount,
                settings = PrompterSettings(targetDurationMinutes = 5),
                engineAvailability = EngineAvailability.Ready(SpeechEngineKind.MLKIT_GENAI_ADVANCED),
                activeEngineKind = SpeechEngineKind.MLKIT_GENAI_ADVANCED,
                isRunning = true,
                currentWordIndex = 4,
                progressFraction = 0.25f,
                elapsedSeconds = 68,
                audioLevel = 0.65f,
                showControls = true
            ),
            resolvedMode = StageMode.HANDHELD,
            activeProfile = StageModeDefaults.handheld,
            timerSnapshot = SpeechPacingCalculator.compute(
                elapsedSeconds = 68,
                totalWords = wordCount,
                currentWordIndex = 4,
                progressFraction = 0.25f,
                configuredWpm = 145,
                targetDurationMinutes = 5
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = {},
            onToggleControls = {},
            onPlayPause = {},
            onReset = {},
            onSwitchMode = {},
            onSelectStageMode = {},
            onToggleMirror = {},
            onNudgeFontSize = {},
            onCycleTargetDuration = {},
            onOpenSettings = {},
            onManualWordAnchor = {},
            onTimedScrollSync = { _, _, _ -> }
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D, widthDp = 900, heightDp = 1200)
@Composable
private fun PrompterTabletLecternPreview() {
    val sampleBody = "Thank you all for joining today's keynote address.\n\n[PAUSE]\n\nWe built BrightCue for speakers on stage, so your tablet lectern reads cleanly at podium distance."
    val tokens = ScriptTokenizer.tokenize(sampleBody)
    val wordCount = tokens.count { it.kind == TokenKind.WORD }
    BrightCueTheme {
        PrompterScreenContent(
            state = PrompterUiState(
                scriptTitle = "Annual Summit Keynote",
                scriptBody = sampleBody,
                tokens = tokens,
                wordCount = wordCount,
                settings = PrompterSettings(
                    stageMode = StageMode.LECTERN,
                    targetDurationMinutes = 10
                ),
                engineAvailability = EngineAvailability.Ready(SpeechEngineKind.MLKIT_GENAI_ADVANCED),
                activeEngineKind = SpeechEngineKind.MLKIT_GENAI_ADVANCED,
                isRunning = true,
                currentWordIndex = 7,
                progressFraction = 0.30f,
                elapsedSeconds = 135,
                audioLevel = 0.72f,
                showControls = true
            ),
            resolvedMode = StageMode.LECTERN,
            activeProfile = StageModeDefaults.lectern,
            timerSnapshot = SpeechPacingCalculator.compute(
                elapsedSeconds = 135,
                totalWords = wordCount,
                currentWordIndex = 7,
                progressFraction = 0.30f,
                configuredWpm = 145,
                targetDurationMinutes = 10
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = {},
            onToggleControls = {},
            onPlayPause = {},
            onReset = {},
            onSwitchMode = {},
            onSelectStageMode = {},
            onToggleMirror = {},
            onNudgeFontSize = {},
            onCycleTargetDuration = {},
            onOpenSettings = {},
            onManualWordAnchor = {},
            onTimedScrollSync = { _, _, _ -> }
        )
    }
}

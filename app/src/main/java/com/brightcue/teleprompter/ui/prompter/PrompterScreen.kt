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
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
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
import com.brightcue.teleprompter.data.model.PrompterSettings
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
import com.brightcue.teleprompter.ui.theme.SpokenSlate
import com.brightcue.teleprompter.ui.theme.WarmIvory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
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
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showMicSettingsDialog by remember { mutableStateOf(false) }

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
            vm.startPlayback()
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
                        vm.startPlayback()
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
                vm.startPlayback()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            vm.startPlayback()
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
        onToggleMirror = vm::toggleMirror,
        onOpenSettings = { showSettingsSheet = true },
        onManualWordAnchor = vm::onManualWordAnchor,
        onTimedScrollSync = vm::onTimedScrollSync
    )

    if (showSettingsSheet) {
        PrompterSettingsSheet(
            settings = state.settings,
            engineAvailability = state.engineAvailability,
            onFontSizeChange = vm::updateFontSize,
            onLineHeightChange = vm::updateLineHeight,
            onHorizontalMarginChange = vm::updateHorizontalMargin,
            onScrollWpmChange = vm::updateScrollWpm,
            onEyeLineChange = vm::updateEyeLineFraction,
            onCountdownChange = vm::updateCountdownSeconds,
            onUseSerifChange = vm::updateUseSerifFont,
            onMirrorChange = vm::updateMirrorHorizontal,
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
                        vm.startPlayback()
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
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onToggleControls: () -> Unit,
    onPlayPause: () -> Unit,
    onReset: () -> Unit,
    onSwitchMode: () -> Unit,
    onToggleMirror: () -> Unit,
    onOpenSettings: () -> Unit,
    onManualWordAnchor: (Int) -> Unit,
    onTimedScrollSync: (wordIndex: Int, progressFraction: Float, reachedEnd: Boolean) -> Unit
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    // Track ONLY genuine touch drags via DragInteraction so programmatic scroll never triggers re-anchor
    var isUserDragging by remember { mutableStateOf(false) }
    var pendingManualReanchor by remember { mutableStateOf(false) }

    val lineHeightPx = with(density) {
        (state.settings.fontSizeSp * state.settings.lineHeightMultiplier).sp.toPx()
    }

    val styledScript = remember(
        state.scriptBody,
        state.tokens,
        state.currentWordIndex,
        state.settings.fontSizeSp
    ) {
        buildStyledScript(
            body = state.scriptBody,
            tokens = state.tokens,
            currentWordIndex = state.currentWordIndex,
            fontSizeSp = state.settings.fontSizeSp
        )
    }

    val latestLayout by rememberUpdatedState(textLayoutResult)
    val latestStyledScript by rememberUpdatedState(styledScript)
    val latestLineHeightPx by rememberUpdatedState(lineHeightPx)
    val latestWpm by rememberUpdatedState(state.settings.scrollWpm)
    val latestWordCount by rememberUpdatedState(state.wordCount)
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

    // Critically-damped smooth auto-scroll chaser for Voice AI, Reset, and typography changes
    LaunchedEffect(
        state.currentWordIndex,
        state.resetGeneration,
        textLayoutResult,
        state.settings.fontSizeSp,
        state.settings.lineHeightMultiplier,
        state.settings.horizontalMarginDp,
        state.settings.eyeLineFraction,
        isUserDragging,
        pendingManualReanchor,
        state.isRunning,
        state.settings.trackingMode
    ) {
        if (isUserDragging || pendingManualReanchor) return@LaunchedEffect
        if (state.isRunning && state.settings.trackingMode == TrackingMode.TIMED_SCROLL) {
            return@LaunchedEffect
        }
        val layout = textLayoutResult ?: return@LaunchedEffect

        val targetY: Float = if (state.currentWordIndex < 0 || styledScript.wordRenderedStartOffsets.isEmpty()) {
            0f
        } else {
            val idx = state.currentWordIndex.coerceIn(0, styledScript.wordRenderedStartOffsets.lastIndex)
            val renderedOffset = styledScript.wordRenderedStartOffsets[idx]
                .coerceIn(0, (styledScript.annotatedText.length - 1).coerceAtLeast(0))
            val line = layout.getLineForOffset(renderedOffset)
            val maxScroll = scrollState.maxValue.toFloat()
            val currentLineTarget = PrompterScrollMath.scrollTargetForLine(
                lineTop = layout.getLineTop(line),
                lineBottom = layout.getLineBottom(line),
                lineHeightPx = lineHeightPx,
                maxScrollPx = maxScroll
            )
            if (line + 1 < layout.lineCount) {
                val nextLineTarget = PrompterScrollMath.scrollTargetForLine(
                    lineTop = layout.getLineTop(line + 1),
                    lineBottom = layout.getLineBottom(line + 1),
                    lineHeightPx = lineHeightPx,
                    maxScrollPx = maxScroll
                )
                val lineStart = layout.getLineStart(line)
                val lineEnd = layout.getLineEnd(line, visibleEnd = true)
                val firstWord = PrompterScrollMath.findFirstWordAtOrAfterOffset(
                    styledScript.wordRenderedStartOffsets,
                    lineStart
                )
                val lastWord = PrompterScrollMath.findWordIndexAtOffset(
                    styledScript.wordRenderedStartOffsets,
                    (lineEnd - 1).coerceAtLeast(lineStart)
                )
                PrompterScrollMath.blendSubLineTarget(
                    currentLineTarget = currentLineTarget,
                    nextLineTarget = nextLineTarget,
                    wordIndex = idx,
                    firstWordOnLine = firstWord,
                    lastWordOnLine = lastWord
                )
            } else {
                currentLineTarget
            }
        }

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
            val viewportHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val eyeLineY = viewportHeightPx * state.settings.eyeLineFraction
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

            // Main scrollable script column (horizontally mirrored ONLY here when enabled)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = state.settings.horizontalMarginDp.dp)
                    .graphicsLayer {
                        scaleX = if (state.settings.mirrorHorizontal) -1f else 1f
                    }
            ) {
                Spacer(modifier = Modifier.height(topSpacerDp))
                Text(
                    text = styledScript.annotatedText,
                    style = TextStyle(
                        fontFamily = if (state.settings.useSerifFont) FontFamily.Serif else FontFamily.SansSerif,
                        fontSize = state.settings.fontSizeSp.sp,
                        lineHeight = (state.settings.fontSizeSp * state.settings.lineHeightMultiplier).sp,
                        // Constant Medium weight prevents line-wrap reflow when words highlight
                        fontWeight = FontWeight.Medium,
                        color = WarmIvory
                    ),
                    onTextLayout = { textLayoutResult = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(bottomSpacerDp))
            }

            // Cue Gold side tick markers on the eye-line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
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

            // Minimal Top HUD
            PrompterTopHud(
                elapsedSeconds = state.elapsedSeconds,
                trackingMode = state.settings.trackingMode,
                isRunning = state.isRunning,
                activeEngineKind = state.activeEngineKind,
                availability = state.engineAvailability,
                audioLevel = state.audioLevel,
                dimmed = state.isRunning && !state.showControls,
                compact = isCompactHeight,
                onNavigateBack = onNavigateBack,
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

            // Floating Glassmorphic Bottom Control Dock
            AnimatedVisibility(
                visible = state.showControls || !state.isRunning,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        horizontal = 20.dp,
                        vertical = if (isCompactHeight) 10.dp else 18.dp
                    )
            ) {
                PrompterControlDock(
                    isRunning = state.isRunning || state.countdownRemaining != null,
                    trackingMode = state.settings.trackingMode,
                    mirrorEnabled = state.settings.mirrorHorizontal,
                    onReset = onReset,
                    onSwitchMode = onSwitchMode,
                    onPlayPause = onPlayPause,
                    onToggleMirror = onToggleMirror,
                    onOpenSettings = onOpenSettings
                )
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
    elapsedSeconds: Int,
    trackingMode: TrackingMode,
    isRunning: Boolean,
    activeEngineKind: SpeechEngineKind?,
    availability: EngineAvailability,
    audioLevel: Float,
    dimmed: Boolean,
    compact: Boolean,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hudAlpha by animateFloatAsState(
        targetValue = if (dimmed) 0.45f else 1f,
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
            activeEngineKind = activeEngineKind,
            availability = availability,
            audioLevel = audioLevel
        )

        Spacer(modifier = Modifier.weight(1f))

        Surface(
            shape = CircleShape,
            color = ObsidianGlass,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Text(
                text = formatElapsed(elapsedSeconds),
                style = MaterialTheme.typography.labelLarge,
                color = WarmIvory,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun LiveEnginePill(
    trackingMode: TrackingMode,
    isRunning: Boolean,
    activeEngineKind: SpeechEngineKind?,
    availability: EngineAvailability,
    audioLevel: Float
) {
    val label = when {
        trackingMode == TrackingMode.TIMED_SCROLL -> "Timed"
        activeEngineKind != null -> activeEngineKind.badgeLabel
        availability is EngineAvailability.Ready -> availability.kind.badgeLabel
        availability is EngineAvailability.Downloadable -> "Download AI"
        availability is EngineAvailability.Downloading -> "Downloading..."
        else -> "Voice AI"
    }

    val accentColor = when {
        trackingMode == TrackingMode.TIMED_SCROLL -> CueGold
        isRunning -> LiveEmerald
        else -> MutedSlate
    }

    Surface(
        shape = CircleShape,
        color = ObsidianGlass,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (trackingMode == TrackingMode.VOICE_AI && isRunning) {
                VoicePulseBars(level = audioLevel, color = LiveEmerald)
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
                color = WarmIvory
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
private fun PrompterControlDock(
    isRunning: Boolean,
    trackingMode: TrackingMode,
    mirrorEnabled: Boolean,
    onReset: () -> Unit,
    onSwitchMode: () -> Unit,
    onPlayPause: () -> Unit,
    onToggleMirror: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = ObsidianGlass,
        border = BorderStroke(1.dp, HairlineBorderStrong),
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            androidx.compose.material3.IconButton(onClick = onReset) {
                Icon(
                    imageVector = Icons.Rounded.Replay,
                    contentDescription = "Reset to start",
                    tint = WarmIvory
                )
            }

            Surface(
                onClick = onSwitchMode,
                shape = CircleShape,
                color = ObsidianElevated,
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (trackingMode == TrackingMode.VOICE_AI) {
                            Icons.Rounded.Mic
                        } else {
                            Icons.Rounded.Speed
                        },
                        contentDescription = null,
                        tint = if (trackingMode == TrackingMode.VOICE_AI) LiveEmerald else CueGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (trackingMode == TrackingMode.VOICE_AI) "AI Voice" else "Timed",
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmIvory
                    )
                }
            }

            Surface(
                onClick = onPlayPause,
                shape = CircleShape,
                color = CueGold,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isRunning) "Pause" else "Start",
                        tint = ObsidianBg,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            androidx.compose.material3.IconButton(onClick = onToggleMirror) {
                Icon(
                    imageVector = Icons.Rounded.Flip,
                    contentDescription = "Toggle mirror",
                    tint = if (mirrorEnabled) CueGold else MutedSlate
                )
            }

            androidx.compose.material3.IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Stage settings",
                    tint = WarmIvory
                )
            }
        }
    }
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

private fun formatElapsed(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun PrompterScreenPreview() {
    val sampleBody = "Good morning, everyone, and thank you for being here today.\n\n[PAUSE]\n\nBrightCue listens on-device and follows your natural voice."
    val tokens = ScriptTokenizer.tokenize(sampleBody)
    BrightCueTheme {
        PrompterScreenContent(
            state = PrompterUiState(
                scriptTitle = "Keynote Opening",
                scriptBody = sampleBody,
                tokens = tokens,
                wordCount = tokens.count { it.kind == TokenKind.WORD },
                settings = PrompterSettings(),
                engineAvailability = EngineAvailability.Ready(SpeechEngineKind.MLKIT_GENAI_ADVANCED),
                activeEngineKind = SpeechEngineKind.MLKIT_GENAI_ADVANCED,
                isRunning = true,
                currentWordIndex = 4,
                progressFraction = 0.25f,
                elapsedSeconds = 18,
                audioLevel = 0.65f,
                showControls = true
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = {},
            onToggleControls = {},
            onPlayPause = {},
            onReset = {},
            onSwitchMode = {},
            onToggleMirror = {},
            onOpenSettings = {},
            onManualWordAnchor = {},
            onTimedScrollSync = { _, _, _ -> }
        )
    }
}

package com.brightcue.teleprompter.ui.prompter

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.core.content.ContextCompat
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
import com.brightcue.teleprompter.ui.theme.CueGoldBorder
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
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PrompterScreen(
    scriptId: String,
    scriptRepository: ScriptRepository,
    settingsRepository: SettingsRepository,
    speechEngineManager: SpeechEngineManager,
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
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showSettingsSheet by remember { mutableStateOf(false) }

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

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.clearStatusMessage()
    }

    // Auto-hide floating HUD 3s after playback starts
    LaunchedEffect(state.isRunning, state.showControls) {
        if (state.isRunning && state.showControls) {
            delay(3_000L)
            vm.setControlsVisible(false)
        }
    }

    fun handlePlayPause() {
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

    PrompterScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNavigateBack = {
            vm.pausePlayback()
            onNavigateBack()
        },
        onToggleControls = vm::toggleControlsVisibility,
        onPlayPause = ::handlePlayPause,
        onReset = vm::resetSession,
        onSwitchMode = {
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
        onManualWordAnchor = vm::onManualWordAnchor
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
    onManualWordAnchor: (Int) -> Unit
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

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

    // Smooth auto-scroll to keep the active word line centered inside the eye-line band
    LaunchedEffect(state.currentWordIndex, textLayoutResult) {
        val layout = textLayoutResult ?: return@LaunchedEffect
        if (scrollState.isScrollInProgress) return@LaunchedEffect

        if (state.currentWordIndex < 0) {
            if (scrollState.value != 0) {
                scrollState.animateScrollTo(0, animationSpec = tween(360, easing = FastOutSlowInEasing))
            }
            return@LaunchedEffect
        }

        val renderedOffset = styledScript.wordRenderedStartOffsets.getOrNull(state.currentWordIndex)
            ?: return@LaunchedEffect
        val safeOffset = renderedOffset.coerceIn(0, (styledScript.annotatedText.length - 1).coerceAtLeast(0))
        val line = layout.getLineForOffset(safeOffset)
        val lineCenterY = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
        val targetScrollY = lineCenterY.roundToInt().coerceIn(0, scrollState.maxValue)

        if (kotlin.math.abs(scrollState.value - targetScrollY) > 4) {
            scrollState.animateScrollTo(
                value = targetScrollY,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
    }

    // Manual drag-to-reposition: snap script word anchor to whatever line sits on the eye-line
    LaunchedEffect(scrollState) {
        var wasDragging = false
        snapshotFlow { scrollState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { dragging ->
                if (wasDragging && !dragging) {
                    val layout = textLayoutResult
                    if (layout != null && styledScript.wordRenderedStartOffsets.isNotEmpty()) {
                        val centerX = layout.size.width / 2f
                        val offset = layout.getOffsetForPosition(
                            Offset(centerX, scrollState.value.toFloat().coerceAtLeast(0f))
                        )
                        val anchoredWordIdx = findWordIndexAtRenderedOffset(
                            wordOffsets = styledScript.wordRenderedStartOffsets,
                            offset = offset
                        )
                        onManualWordAnchor(anchoredWordIdx)
                    }
                }
                wasDragging = dragging
            }
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ObsidianElevated,
                    contentColor = WarmIvory,
                    actionColor = CueGold,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onToggleControls() })
                }
        ) {
            val viewportHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val eyeLineY = viewportHeightPx * state.settings.eyeLineFraction
            val bandHeightPx = with(density) {
                (state.settings.fontSizeSp * state.settings.lineHeightMultiplier * 1.30f).sp.toPx()
            }
            val topSpacerDp = with(density) { eyeLineY.toDp() }
            val bottomSpacerDp = with(density) { (viewportHeightPx * 0.72f).toDp() }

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
                        fontWeight = FontWeight.Normal,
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
                    .offset { IntOffset(0, (eyeLineY - with(density) { 6.dp.toPx() }).roundToInt()) }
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

            // Top and bottom soft edge vignettes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(ObsidianBg, ObsidianBg.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.75f), ObsidianBg)
                        )
                    )
            )

            // Top progress hairline
            val animatedProgress by animateFloatAsState(
                targetValue = state.progressFraction,
                animationSpec = tween(250),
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
                onNavigateBack = onNavigateBack,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
            )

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
                    .padding(horizontal = 20.dp, vertical = 18.dp)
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
            .padding(horizontal = 14.dp, vertical = 12.dp)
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
            IconButton(onClick = onReset) {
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

            IconButton(onClick = onToggleMirror) {
                Icon(
                    imageVector = Icons.Rounded.Flip,
                    contentDescription = "Toggle mirror",
                    tint = if (mirrorEnabled) CueGold else MutedSlate
                )
            }

            IconButton(onClick = onOpenSettings) {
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
    val wordRenderedStartOffsets: IntArray
)

private fun buildStyledScript(
    body: String,
    tokens: List<ScriptToken>,
    currentWordIndex: Int,
    fontSizeSp: Float
): StyledScriptResult {
    val wordCount = tokens.count { it.kind == TokenKind.WORD }
    val offsets = IntArray(wordCount)
    var cursor = 0

    val annotated = buildAnnotatedString {
        for (token in tokens) {
            if (token.startChar > cursor) {
                append(body.substring(cursor, token.startChar))
            }

            when (token.kind) {
                TokenKind.CUE -> {
                    val cueDisplay = " · ${token.normalized} · "
                    pushStyle(
                        SpanStyle(
                            color = CueGold,
                            background = CueGoldDim,
                            fontSize = (fontSizeSp * 0.45f).coerceAtLeast(13f).sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.5.sp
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
                    val style = when {
                        currentWordIndex >= 0 && token.wordIndex < currentWordIndex -> {
                            SpanStyle(color = SpokenSlate)
                        }

                        token.wordIndex == currentWordIndex -> {
                            SpanStyle(
                                color = WarmIvory,
                                background = CueGoldDim,
                                fontWeight = FontWeight.SemiBold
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
        wordRenderedStartOffsets = offsets
    )
}

private fun findWordIndexAtRenderedOffset(wordOffsets: IntArray, offset: Int): Int {
    if (wordOffsets.isEmpty()) return -1
    var lo = 0
    var hi = wordOffsets.lastIndex
    var best = 0
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (wordOffsets[mid] <= offset) {
            best = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return best
}

private fun formatElapsed(totalSeconds: Int): String {
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format("%02d:%02d", mins, secs)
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
            onManualWordAnchor = {}
        )
    }
}

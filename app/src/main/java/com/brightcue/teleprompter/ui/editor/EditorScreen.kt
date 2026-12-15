package com.brightcue.teleprompter.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.ui.theme.BrightCueTheme
import com.brightcue.teleprompter.ui.theme.CueGold
import com.brightcue.teleprompter.ui.theme.HairlineBorder
import com.brightcue.teleprompter.ui.theme.MutedSlate
import com.brightcue.teleprompter.ui.theme.ObsidianBg
import com.brightcue.teleprompter.ui.theme.ObsidianElevated
import com.brightcue.teleprompter.ui.theme.ObsidianSurface
import com.brightcue.teleprompter.ui.theme.SoftCoral
import com.brightcue.teleprompter.ui.theme.SpokenSlate
import com.brightcue.teleprompter.ui.theme.WarmIvory

@Composable
fun EditorScreen(
    scriptId: String,
    scriptRepository: ScriptRepository,
    settingsRepository: SettingsRepository,
    onNavigateBack: () -> Unit,
    onStartPrompt: (String) -> Unit
) {
    val vm: EditorViewModel = viewModel(
        factory = EditorViewModel.Factory(scriptId, scriptRepository, settingsRepository)
    )
    val state by vm.uiState.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        onDispose {
            vm.saveImmediately()
        }
    }

    EditorScreenContent(
        state = state,
        onTitleChange = vm::onTitleChange,
        onBodyChange = vm::onBodyChange,
        onBack = {
            vm.saveImmediately {
                onNavigateBack()
            }
        },
        onPrompt = {
            vm.saveImmediately { id ->
                onStartPrompt(id)
            }
        }
    )
}

@Composable
fun EditorScreenContent(
    state: EditorUiState,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onBack: () -> Unit,
    onPrompt: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var showClearDialog by remember { mutableStateOf(false) }

    var bodyFieldValue by remember {
        mutableStateOf(TextFieldValue(text = state.body, selection = TextRange(state.body.length)))
    }

    LaunchedEffect(state.isLoaded, state.body) {
        if (state.body != bodyFieldValue.text) {
            bodyFieldValue = TextFieldValue(
                text = state.body,
                selection = TextRange(state.body.length)
            )
        }
    }

    fun insertAtCursor(snippet: String) {
        val current = bodyFieldValue
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val updatedText = buildString {
            append(current.text.substring(0, start))
            append(snippet)
            append(current.text.substring(end))
        }
        val nextCursor = start + snippet.length
        bodyFieldValue = TextFieldValue(
            text = updatedText,
            selection = TextRange(nextCursor)
        )
        onBodyChange(updatedText)
    }

    Scaffold(
        containerColor = ObsidianBg,
        bottomBar = {
            EditorToolbar(
                hasBody = state.body.isNotBlank(),
                onInsertCue = { cue ->
                    val start = bodyFieldValue.selection.min.coerceIn(0, bodyFieldValue.text.length)
                    val textBefore = bodyFieldValue.text.substring(0, start)
                    val prefix = if (textBefore.isEmpty() || textBefore.endsWith("\n")) "" else "\n\n"
                    insertAtCursor("$prefix$cue\n\n")
                },
                onPaste = {
                    val clip = clipboardManager.getText()?.text
                    if (!clip.isNullOrEmpty()) {
                        insertAtCursor(clip)
                    }
                },
                onRequestClear = { showClearDialog = true }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                EditorTopBar(
                wordCount = state.wordCount,
                formattedDuration = state.formattedDuration,
                canPrompt = state.body.isNotBlank(),
                onBack = onBack,
                onPrompt = onPrompt
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                BasicTextField(
                    value = state.title,
                    onValueChange = onTitleChange,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(color = WarmIvory),
                    cursorBrush = SolidColor(CueGold),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { innerTextField ->
                        Box {
                            if (state.title.isEmpty()) {
                                Text(
                                    text = "Script Title",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SpokenSlate
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(18.dp))

                BasicTextField(
                    value = bodyFieldValue,
                    onValueChange = { updated ->
                        bodyFieldValue = updated
                        if (updated.text != state.body) {
                            onBodyChange(updated.text)
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = WarmIvory,
                        fontSize = 18.sp,
                        lineHeight = 28.sp
                    ),
                    cursorBrush = SolidColor(CueGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 420.dp),
                    decorationBox = { innerTextField ->
                        Box {
                            if (bodyFieldValue.text.isEmpty()) {
                                Text(
                                    text = "Write or paste your script here.\n\nTip: Insert [PAUSE] or [BEAT] cues for natural breathing moments on stage or on camera.",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 18.sp,
                                        lineHeight = 28.sp
                                    ),
                                    color = SpokenSlate
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
        }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = ObsidianElevated,
            titleContentColor = WarmIvory,
            textContentColor = MutedSlate,
            title = { Text("Clear script text?") },
            text = { Text("This will remove the body text of this script.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        bodyFieldValue = TextFieldValue("")
                        onBodyChange("")
                    }
                ) {
                    Text("Clear", color = SoftCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = MutedSlate)
                }
            }
        )
    }
}

@Composable
private fun EditorTopBar(
    wordCount: Int,
    formattedDuration: String,
    canPrompt: Boolean,
    onBack: () -> Unit,
    onPrompt: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = WarmIvory
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Surface(
            shape = CircleShape,
            color = ObsidianSurface,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Text(
                text = "$wordCount words  ·  ~$formattedDuration",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onPrompt,
            enabled = canPrompt,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CueGold,
                contentColor = ObsidianBg,
                disabledContainerColor = ObsidianElevated,
                disabledContentColor = SpokenSlate
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Prompt",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun EditorToolbar(
    hasBody: Boolean,
    onInsertCue: (String) -> Unit,
    onPaste: () -> Unit,
    onRequestClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSurface)
            .imePadding()
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = HairlineBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorActionChip(
                label = "+ Pause",
                icon = Icons.Rounded.PauseCircleOutline,
                tint = CueGold,
                onClick = { onInsertCue("[PAUSE]") }
            )
            EditorActionChip(
                label = "+ Beat",
                icon = null,
                tint = CueGold,
                onClick = { onInsertCue("[BEAT]") }
            )
            EditorActionChip(
                label = "Paste",
                icon = Icons.Rounded.ContentPaste,
                tint = WarmIvory,
                onClick = onPaste
            )
            Spacer(modifier = Modifier.weight(1f))
            if (hasBody) {
                EditorActionChip(
                    label = "Clear",
                    icon = Icons.Rounded.DeleteSweep,
                    tint = SoftCoral,
                    onClick = onRequestClear
                )
            }
        }
    }
}

@Composable
private fun EditorActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tint
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun EditorScreenPreview() {
    BrightCueTheme {
        EditorScreenContent(
            state = EditorUiState(
                scriptId = "1",
                title = "Product Keynote — Opening",
                body = "Good morning everyone, and thank you for being here today.\n\n[PAUSE]\n\nBrightCue tracks your natural cadence on-device.",
                wordCount = 19,
                formattedDuration = "8s",
                isLoaded = true
            ),
            onTitleChange = {},
            onBodyChange = {},
            onBack = {},
            onPrompt = {}
        )
    }
}

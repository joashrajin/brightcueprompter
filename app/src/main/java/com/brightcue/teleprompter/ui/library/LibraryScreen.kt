package com.brightcue.teleprompter.ui.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.data.model.Script
import com.brightcue.teleprompter.speech.engine.EngineAvailability
import com.brightcue.teleprompter.speech.engine.SpeechEngineKind
import com.brightcue.teleprompter.speech.engine.SpeechEngineManager
import com.brightcue.teleprompter.ui.theme.BrightCueTheme
import com.brightcue.teleprompter.ui.theme.CueGold
import com.brightcue.teleprompter.ui.theme.CueGoldBorder
import com.brightcue.teleprompter.ui.theme.CueGoldDim
import com.brightcue.teleprompter.ui.theme.HairlineBorder
import com.brightcue.teleprompter.ui.theme.LiveEmerald
import com.brightcue.teleprompter.ui.theme.MutedSlate
import com.brightcue.teleprompter.ui.theme.ObsidianBg
import com.brightcue.teleprompter.ui.theme.ObsidianElevated
import com.brightcue.teleprompter.ui.theme.ObsidianSurface
import com.brightcue.teleprompter.ui.theme.SoftCoral
import com.brightcue.teleprompter.ui.theme.SpokenSlate
import com.brightcue.teleprompter.ui.theme.WarmIvory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(
    scriptRepository: ScriptRepository,
    settingsRepository: SettingsRepository,
    speechEngineManager: SpeechEngineManager,
    onOpenEditor: (String) -> Unit,
    onOpenPrompter: (String) -> Unit
) {
    val vm: LibraryViewModel = viewModel(
        factory = LibraryViewModel.Factory(
            scriptRepository = scriptRepository,
            settingsRepository = settingsRepository,
            speechEngineManager = speechEngineManager
        )
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showAiDialog by remember { mutableStateOf(false) }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val imported = readTextDocument(context, uri)
            if (imported == null) {
                snackbarHostState.showSnackbar(
                    message = "Could not import text from that file.",
                    duration = SnackbarDuration.Short
                )
            } else {
                vm.importScript(imported.first, imported.second, onOpenEditor)
            }
        }
    }

    LibraryScreenContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onSearchQueryChange = vm::onSearchQueryChange,
        onOpenEditor = onOpenEditor,
        onOpenPrompter = onOpenPrompter,
        onCreateNewScript = { vm.createNewScript(onOpenEditor) },
        onImportScript = {
            importDocumentLauncher.launch(arrayOf("text/plain", "text/markdown", "text/*"))
        },
        onDuplicateScript = vm::duplicateScript,
        onDeleteScript = { id ->
            vm.deleteScript(id) { title ->
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = "Deleted \"$title\"",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        vm.restoreLastDeleted()
                    }
                }
            }
        },
        onOpenAiDialog = { showAiDialog = true }
    )

    if (showAiDialog) {
        AiEngineStatusDialog(
            availability = state.engineAvailability,
            onDownload = vm::downloadOnDeviceModel,
            onRefresh = vm::refreshAiStatus,
            onDismiss = { showAiDialog = false }
        )
    }
}

@Composable
fun LibraryScreenContent(
    state: LibraryUiState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String) -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenPrompter: (String) -> Unit,
    onCreateNewScript: () -> Unit,
    onImportScript: () -> Unit,
    onDuplicateScript: (String) -> Unit,
    onDeleteScript: (String) -> Unit,
    onOpenAiDialog: () -> Unit
) {
    var searchExpanded by remember { mutableStateOf(false) }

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
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateNewScript,
                modifier = Modifier.navigationBarsPadding(),
                shape = RoundedCornerShape(18.dp),
                containerColor = CueGold,
                contentColor = ObsidianBg,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = "New Script",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            LibraryHeader(
                availability = state.engineAvailability,
                searchExpanded = searchExpanded,
                onToggleSearch = {
                    searchExpanded = !searchExpanded
                    if (!searchExpanded) onSearchQueryChange("")
                },
                onImportScript = onImportScript,
                onOpenAiDialog = onOpenAiDialog
            )

            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    placeholder = {
                        Text("Search scripts...", color = MutedSlate)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MutedSlate
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MutedSlate
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CueGoldBorder,
                        unfocusedBorderColor = HairlineBorder,
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedTextColor = WarmIvory,
                        unfocusedTextColor = WarmIvory,
                        cursorColor = CueGold
                    )
                )
            }

            if (state.scripts.isEmpty()) {
                LibraryEmptyState(
                    isSearching = state.searchQuery.isNotBlank(),
                    onCreateNewScript = onCreateNewScript
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 10.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.scripts, key = { it.id }) { script ->
                        ScriptCard(
                            script = script,
                            wpm = state.wpm,
                            onEdit = { onOpenEditor(script.id) },
                            onPrompt = { onOpenPrompter(script.id) },
                            onDuplicate = { onDuplicateScript(script.id) },
                            onDelete = { onDeleteScript(script.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    availability: EngineAvailability,
    searchExpanded: Boolean,
    onToggleSearch: () -> Unit,
    onImportScript: () -> Unit,
    onOpenAiDialog: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "BrightCue",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp),
                color = WarmIvory
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(CueGold)
            )
        }

        AiStatusPill(
            availability = availability,
            onClick = onOpenAiDialog
        )

        Spacer(modifier = Modifier.width(6.dp))

        Surface(
            onClick = onImportScript,
            shape = CircleShape,
            color = ObsidianSurface,
            border = BorderStroke(1.dp, HairlineBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.FileOpen,
                    contentDescription = "Import text script",
                    tint = WarmIvory,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Import",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmIvory
                )
            }
        }

        IconButton(onClick = onToggleSearch) {
            Icon(
                imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = "Search scripts",
                tint = if (searchExpanded) CueGold else MutedSlate
            )
        }
    }
}

@Composable
private fun AiStatusPill(
    availability: EngineAvailability,
    onClick: () -> Unit
) {
    val (dotColor, label) = when (availability) {
        EngineAvailability.Checking -> MutedSlate to "Checking AI"
        is EngineAvailability.Ready -> when (availability.kind) {
            SpeechEngineKind.MLKIT_GENAI_ADVANCED -> LiveEmerald to "Gemini Nano"
            SpeechEngineKind.MLKIT_ON_DEVICE_BASIC -> LiveEmerald to "On-Device AI"
            SpeechEngineKind.ANDROID_ON_DEVICE -> LiveEmerald to "On-Device"
            SpeechEngineKind.ANDROID_STANDARD -> CueGold to "System Speech"
            SpeechEngineKind.UNAVAILABLE -> MutedSlate to "Timed Mode"
        }
        is EngineAvailability.Downloadable -> CueGold to "Download AI"
        is EngineAvailability.Downloading -> CueGold to "Downloading"
        is EngineAvailability.Unavailable -> MutedSlate to "Timed Mode"
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ObsidianSurface,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = WarmIvory
            )
        }
    }
}

@Composable
private fun ScriptCard(
    script: Script,
    wpm: Int,
    onEdit: () -> Unit,
    onPrompt: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
    ) {
        Column(
            modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 16.dp, bottom = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = script.title.ifBlank { "Untitled Script" },
                    style = MaterialTheme.typography.titleLarge,
                    color = if (script.title.isBlank()) MutedSlate else WarmIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    onClick = onPrompt,
                    shape = CircleShape,
                    color = CueGoldDim,
                    border = BorderStroke(1.dp, CueGoldBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Start prompting",
                            tint = CueGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Prompt",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = CueGold
                        )
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Script options",
                            tint = MutedSlate
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = ObsidianElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Script", color = WarmIvory) },
                            leadingIcon = {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, tint = WarmIvory)
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate", color = WarmIvory) },
                            leadingIcon = {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = WarmIvory)
                            },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = SoftCoral) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = SoftCoral)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = script.previewExcerpt,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 12.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            val relativeTime = remember(script.updatedAtEpochMs) {
                DateUtils.getRelativeTimeSpanString(
                    script.updatedAtEpochMs,
                    System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS
                ).toString()
            }

            Text(
                text = "${script.wordCount} words  ·  ${script.formattedDuration(wpm)}  ·  $relativeTime",
                style = MaterialTheme.typography.labelSmall,
                color = SpokenSlate
            )
        }
    }
}

@Composable
private fun LibraryEmptyState(
    isSearching: Boolean,
    onCreateNewScript: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                tint = CueGold,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = if (isSearching) "No matching scripts" else "Your stage is clear",
                style = MaterialTheme.typography.titleLarge,
                color = WarmIvory
            )
            Text(
                text = if (isSearching) {
                    "Try another keyword or clear your search."
                } else {
                    "Create a script to practice with live on-device AI speech tracking."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate
            )
            if (!isSearching) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onCreateNewScript,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CueGold,
                        contentColor = ObsidianBg
                    )
                ) {
                    Text("Write First Script", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun AiEngineStatusDialog(
    availability: EngineAvailability,
    onDownload: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        titleContentColor = WarmIvory,
        textContentColor = MutedSlate,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = CueGold
            )
        },
        title = {
            Text(
                text = "On-Device Speech AI",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (availability) {
                    EngineAvailability.Checking -> {
                        Text("Inspecting device NPU / AICore and speech capabilities...")
                    }

                    is EngineAvailability.Ready -> {
                        Text(
                            text = availability.kind.displayName,
                            color = WarmIvory,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (availability.kind.isOnDevice) {
                                "Audio is processed locally on your device for instant, private teleprompter tracking with zero cloud latency."
                            } else {
                                "Hardware on-device GenAI is unavailable on this device, so BrightCue uses the system speech engine with Timed Scroll always available."
                            }
                        )
                    }

                    is EngineAvailability.Downloadable -> {
                        Text(
                            text = "${availability.kind.displayName} is ready to download.",
                            color = WarmIvory,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Download the local speech model once via AICore for offline, low-latency voice tracking."
                        )
                    }

                    is EngineAvailability.Downloading -> {
                        Text(
                            text = "Downloading ${availability.kind.badgeLabel} model...",
                            color = WarmIvory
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
                        Text(availability.reason)
                    }
                }
            }
        },
        confirmButton = {
            when (availability) {
                is EngineAvailability.Downloadable -> {
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CueGold,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Model")
                    }
                }

                else -> {
                    TextButton(onClick = onDismiss) {
                        Text("Done", color = CueGold)
                    }
                }
            }
        },
        dismissButton = {
            if (availability !is EngineAvailability.Downloading) {
                TextButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Refresh", color = MutedSlate)
                }
            }
        }
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun LibraryScreenPreview() {
    BrightCueTheme {
        LibraryScreenContent(
            state = LibraryUiState(
                scripts = listOf(
                    Script(
                        id = "1",
                        title = "Product Keynote — Opening",
                        body = "Good morning everyone, and thank you for being here today. [PAUSE] Today we unveil BrightCue.",
                        updatedAtEpochMs = System.currentTimeMillis()
                    ),
                    Script(
                        id = "2",
                        title = "60-Second Camera Take",
                        body = "Most creators read too fast because they chase a fixed timer. Let your voice lead.",
                        updatedAtEpochMs = System.currentTimeMillis() - 3_600_000L
                    )
                ),
                engineAvailability = EngineAvailability.Ready(SpeechEngineKind.MLKIT_GENAI_ADVANCED)
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onSearchQueryChange = {},
            onOpenEditor = {},
            onOpenPrompter = {},
            onCreateNewScript = {},
            onImportScript = {},
            onDuplicateScript = {},
            onDeleteScript = {},
            onOpenAiDialog = {}
        )
    }
}

private suspend fun readTextDocument(context: Context, uri: Uri): Pair<String, String>? =
    withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                it.readText()
            }?.trim().orEmpty()
            if (content.isEmpty()) return@runCatching null

            var fileName: String? = null
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = cursor.getString(idx)
                }
            }
            val cleanTitle = fileName
                ?.replace(Regex("\\.(txt|md|markdown)$", RegexOption.IGNORE_CASE), "")
                ?.trim()
                ?.ifBlank { "Imported Script" }
                ?: "Imported Script"

            cleanTitle to content
        }.getOrNull()
    }

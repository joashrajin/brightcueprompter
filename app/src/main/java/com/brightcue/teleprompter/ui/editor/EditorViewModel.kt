package com.brightcue.teleprompter.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.data.model.Script
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val scriptId: String = "",
    val title: String = "",
    val body: String = "",
    val wordCount: Int = 0,
    val formattedDuration: String = "0s",
    val isLoaded: Boolean = false
)

@OptIn(FlowPreview::class)
class EditorViewModel(
    private val scriptId: String,
    private val scriptRepository: ScriptRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private var currentWpm: Int = 145
    private var lastPersistedTitle: String = ""
    private var lastPersistedBody: String = ""

    private val _uiState = MutableStateFlow(EditorUiState(scriptId = scriptId))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val pendingSaveTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            currentWpm = settings.scrollWpm
            val existing = scriptRepository.getScript(scriptId)
                ?: scriptRepository.createScript()
            lastPersistedTitle = existing.title
            lastPersistedBody = existing.body

            _uiState.value = EditorUiState(
                scriptId = existing.id,
                title = existing.title,
                body = existing.body,
                wordCount = existing.wordCount,
                formattedDuration = existing.formattedDuration(currentWpm),
                isLoaded = true
            )
        }

        viewModelScope.launch {
            pendingSaveTrigger
                .debounce(400L)
                .collectLatest { trigger ->
                    if (trigger > 0) {
                        persistIfDirty()
                    }
                }
        }
    }

    fun onTitleChange(newTitle: String) {
        _uiState.update { state ->
            state.copy(title = newTitle)
        }
        pendingSaveTrigger.value += 1
    }

    fun onBodyChange(newBody: String) {
        val temp = Script(
            id = _uiState.value.scriptId,
            title = _uiState.value.title,
            body = newBody,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        _uiState.update { state ->
            state.copy(
                body = newBody,
                wordCount = temp.wordCount,
                formattedDuration = temp.formattedDuration(currentWpm)
            )
        }
        pendingSaveTrigger.value += 1
    }

    fun saveImmediately(onSaved: ((String) -> Unit)? = null) {
        if (onSaved == null) {
            val snapshot = buildDirtySnapshot() ?: return
            scriptRepository.saveScriptAsync(snapshot)
            return
        }
        viewModelScope.launch {
            persistIfDirty()
            onSaved(_uiState.value.scriptId)
        }
    }

    private fun buildDirtySnapshot(): Script? {
        val state = _uiState.value
        if (!state.isLoaded) return null
        if (state.title == lastPersistedTitle && state.body == lastPersistedBody) return null
        lastPersistedTitle = state.title
        lastPersistedBody = state.body
        return Script(
            id = state.scriptId,
            title = state.title,
            body = state.body,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    override fun onCleared() {
        super.onCleared()
        buildDirtySnapshot()?.let { scriptRepository.saveScriptAsync(it) }
    }

    private suspend fun persistIfDirty() {
        val state = _uiState.value
        if (!state.isLoaded) return
        if (state.title == lastPersistedTitle && state.body == lastPersistedBody) return

        val updated = Script(
            id = state.scriptId,
            title = state.title,
            body = state.body,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        scriptRepository.saveScript(updated)
        lastPersistedTitle = state.title
        lastPersistedBody = state.body
    }

    class Factory(
        private val scriptId: String,
        private val scriptRepository: ScriptRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return EditorViewModel(scriptId, scriptRepository, settingsRepository) as T
        }
    }
}

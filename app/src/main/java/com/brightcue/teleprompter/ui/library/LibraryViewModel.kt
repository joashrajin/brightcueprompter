package com.brightcue.teleprompter.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.data.model.PrompterSettings
import com.brightcue.teleprompter.data.model.Script
import com.brightcue.teleprompter.speech.engine.EngineAvailability
import com.brightcue.teleprompter.speech.engine.SpeechEngineManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val scripts: List<Script> = emptyList(),
    val searchQuery: String = "",
    val wpm: Int = 145,
    val engineAvailability: EngineAvailability = EngineAvailability.Checking
)

class LibraryViewModel(
    private val scriptRepository: ScriptRepository,
    settingsRepository: SettingsRepository,
    private val speechEngineManager: SpeechEngineManager
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private var lastDeletedScript: Script? = null

    val uiState: StateFlow<LibraryUiState> = combine(
        scriptRepository.scripts,
        searchQuery,
        settingsRepository.settings,
        speechEngineManager.availability
    ) { scripts, query, settings, availability ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            scripts
        } else {
            scripts.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.body.contains(trimmed, ignoreCase = true)
            }
        }
        LibraryUiState(
            scripts = filtered,
            searchQuery = query,
            wpm = settings.scrollWpm,
            engineAvailability = availability
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun createNewScript(onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val created = scriptRepository.createScript()
            onCreated(created.id)
        }
    }

    fun importScript(title: String, body: String, onImported: (String) -> Unit) {
        viewModelScope.launch {
            val created = scriptRepository.createScript(title = title, body = body)
            onImported(created.id)
        }
    }

    fun duplicateScript(id: String) {
        viewModelScope.launch {
            scriptRepository.duplicateScript(id)
        }
    }

    fun deleteScript(id: String, onDeleted: (String) -> Unit) {
        viewModelScope.launch {
            val deleted = scriptRepository.deleteScript(id)
            if (deleted != null) {
                lastDeletedScript = deleted
                val label = deleted.title.ifBlank { "Untitled Script" }
                onDeleted(label)
            }
        }
    }

    fun restoreLastDeleted() {
        val target = lastDeletedScript ?: return
        lastDeletedScript = null
        viewModelScope.launch {
            scriptRepository.restoreScript(target)
        }
    }

    fun refreshAiStatus() {
        viewModelScope.launch {
            speechEngineManager.refreshAvailability(force = true)
        }
    }

    fun downloadOnDeviceModel() {
        speechEngineManager.downloadOnDeviceModel()
    }

    class Factory(
        private val scriptRepository: ScriptRepository,
        private val settingsRepository: SettingsRepository,
        private val speechEngineManager: SpeechEngineManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(scriptRepository, settingsRepository, speechEngineManager) as T
        }
    }
}

package com.brightcue.teleprompter.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SharedScriptDraft(
    val title: String,
    val body: String
)

class IncomingShareController {

    private val _pendingShare = MutableStateFlow<SharedScriptDraft?>(null)
    val pendingShare: StateFlow<SharedScriptDraft?> = _pendingShare.asStateFlow()

    fun submit(title: String?, body: String?) {
        val cleanedBody = body?.trim().orEmpty()
        if (cleanedBody.isEmpty()) return
        val cleanedTitle = title?.trim().orEmpty().ifBlank {
            deriveTitleFromBody(cleanedBody)
        }
        _pendingShare.value = SharedScriptDraft(
            title = cleanedTitle,
            body = cleanedBody
        )
    }

    fun consume() {
        _pendingShare.value = null
    }

    private fun deriveTitleFromBody(body: String): String {
        val firstLine = body.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        if (firstLine.isEmpty()) return "Shared Script"
        return if (firstLine.length <= 42) firstLine else "${firstLine.take(39).trimEnd()}..."
    }
}

package com.brightcue.teleprompter.data

import android.content.Context
import com.brightcue.teleprompter.data.model.Script
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class ScriptRepository(private val context: Context) {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val mutex = Mutex()
    private val scriptsFile = File(context.filesDir, "scripts.json")

    private val _scripts = MutableStateFlow(loadOrSeedInitialScripts())
    val scripts: StateFlow<List<Script>> = _scripts.asStateFlow()

    fun getScript(id: String): Script? = _scripts.value.firstOrNull { it.id == id }

    suspend fun createScript(title: String = "", body: String = ""): Script = mutex.withLock {
        val now = System.currentTimeMillis()
        val created = Script(
            id = UUID.randomUUID().toString(),
            title = title,
            body = body,
            updatedAtEpochMs = now
        )
        val updated = (listOf(created) + _scripts.value).sortedByDescending { it.updatedAtEpochMs }
        persistLocked(updated)
        created
    }

    suspend fun saveScript(script: Script) = mutex.withLock {
        val normalized = script.copy(updatedAtEpochMs = System.currentTimeMillis())
        val current = _scripts.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == normalized.id }
        if (existingIdx >= 0) {
            current[existingIdx] = normalized
        } else {
            current.add(0, normalized)
        }
        val sorted = current.sortedByDescending { it.updatedAtEpochMs }
        persistLocked(sorted)
    }

    fun saveScriptAsync(script: Script) {
        repoScope.launch {
            saveScript(script)
        }
    }

    suspend fun duplicateScript(id: String): Script? = mutex.withLock {
        val original = _scripts.value.firstOrNull { it.id == id } ?: return@withLock null
        val copyTitle = if (original.title.isBlank()) {
            "Untitled Copy"
        } else {
            "${original.title} (Copy)"
        }
        val duplicated = original.copy(
            id = UUID.randomUUID().toString(),
            title = copyTitle,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        val updated = (listOf(duplicated) + _scripts.value).sortedByDescending { it.updatedAtEpochMs }
        persistLocked(updated)
        duplicated
    }

    suspend fun deleteScript(id: String): Script? = mutex.withLock {
        val target = _scripts.value.firstOrNull { it.id == id } ?: return@withLock null
        val updated = _scripts.value.filterNot { it.id == id }
        persistLocked(updated)
        target
    }

    suspend fun restoreScript(script: Script) = mutex.withLock {
        if (_scripts.value.any { it.id == script.id }) return@withLock
        val updated = (_scripts.value + script).sortedByDescending { it.updatedAtEpochMs }
        persistLocked(updated)
    }

    private suspend fun persistLocked(list: List<Script>) {
        _scripts.value = list
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(context.filesDir, "scripts.json.tmp")
                tmp.writeText(json.encodeToString(list))
                if (!tmp.renameTo(scriptsFile)) {
                    tmp.copyTo(scriptsFile, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }

    private fun loadOrSeedInitialScripts(): List<Script> {
        if (scriptsFile.exists()) {
            val loaded = runCatching {
                json.decodeFromString<List<Script>>(scriptsFile.readText())
            }.getOrNull()
            if (loaded != null) {
                return loaded.sortedByDescending { it.updatedAtEpochMs }
            }
        }
        val seeded = starterScripts()
        runCatching {
            scriptsFile.writeText(json.encodeToString(seeded))
        }
        return seeded
    }

    private fun starterScripts(): List<Script> {
        val now = System.currentTimeMillis()
        return listOf(
            Script(
                id = "starter-keynote",
                title = "Product Keynote — Opening",
                body = """
                    Good morning, everyone, and thank you for being here today.

                    [PAUSE]

                    Every meaningful tool starts with a simple observation. When you are speaking to an audience or looking straight into a camera lens, the last thing you want to worry about is whether the screen will keep up with your voice.

                    [BEAT]

                    Today, we are introducing a calmer, smarter way to deliver your best work. On compatible devices, BrightCue listens locally on-device and follows your natural cadence in real time.

                    Pause to emphasize a point, take a breath, or ad-lib a thought — the script waits right where you left off and glides forward the moment you continue.

                    [SMILE]

                    Let us take a look at what happens when technology steps out of the way and lets your voice lead.
                """.trimIndent(),
                updatedAtEpochMs = now
            ),
            Script(
                id = "starter-camera-take",
                title = "60-Second Camera Take",
                body = """
                    Here is a quick tip that will immediately make your on-camera videos feel more natural.

                    [PAUSE]

                    Most creators read too fast because they are chasing a scrolling timer. Instead of matching the speed of your teleprompter, let your teleprompter match the speed of you.

                    [BREATHE]

                    Try speaking the next sentence a little slower than feels normal. Notice how BrightCue holds steady during your pause and highlights each phrase as you land it.

                    When you finish your thought, wrap up cleanly, keep your eyes on the lens for one extra beat, and cut.
                """.trimIndent(),
                updatedAtEpochMs = now - 60_000L
            )
        )
    }
}

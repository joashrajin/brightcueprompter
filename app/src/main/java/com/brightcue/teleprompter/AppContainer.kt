package com.brightcue.teleprompter

import android.content.Context
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.speech.engine.SpeechEngineManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val scriptRepository: ScriptRepository by lazy {
        ScriptRepository(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    val speechEngineManager: SpeechEngineManager by lazy {
        SpeechEngineManager(appContext)
    }
}

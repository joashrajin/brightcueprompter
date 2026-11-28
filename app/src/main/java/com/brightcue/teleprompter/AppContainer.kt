package com.brightcue.teleprompter

import android.content.Context
import com.brightcue.teleprompter.data.IncomingShareController
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.speech.engine.SpeechEngineManager
import com.brightcue.teleprompter.ui.prompter.HardwareRemoteController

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

    val hardwareRemoteController: HardwareRemoteController by lazy {
        HardwareRemoteController()
    }

    val incomingShareController: IncomingShareController by lazy {
        IncomingShareController()
    }
}

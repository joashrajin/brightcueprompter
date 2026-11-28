package com.brightcue.teleprompter

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.brightcue.teleprompter.ui.navigation.BrightCueNavHost
import com.brightcue.teleprompter.ui.theme.BrightCueTheme

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        appContainer = (application as BrightCueApplication).container
        handleIncomingIntent(intent)

        setContent {
            BrightCueTheme {
                BrightCueNavHost(container = appContainer)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (::appContainer.isInitialized &&
            appContainer.hardwareRemoteController.dispatchKeyCode(
                keyCode = keyCode,
                repeatCount = event?.repeatCount ?: 0
            )
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (::appContainer.isInitialized &&
            appContainer.hardwareRemoteController.shouldInterceptKeyCode(keyCode)
        ) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        if (intent.type?.startsWith("text/") != true) return

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        appContainer.incomingShareController.submit(
            title = sharedSubject,
            body = sharedText
        )
    }
}

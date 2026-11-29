package com.brightcue.teleprompter

import android.content.ContentResolver
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import com.brightcue.teleprompter.data.ScriptDocumentParser
import com.brightcue.teleprompter.ui.navigation.BrightCueNavHost
import com.brightcue.teleprompter.ui.theme.BrightCueTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        appContainer = (application as BrightCueApplication).container
        // A recreated activity (rotation, process restore) or a relaunch from Recents
        // still carries the original intent, which has already been imported.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) {
            handleIncomingIntent(intent)
        }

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
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
                if (streamUri != null) {
                    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                    importFromUri(streamUri, fallbackTitle = subject)
                    return
                }
                if (intent.type?.startsWith("text/") == true) {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
                    if (!sharedText.isNullOrBlank()) {
                        val parsed = ScriptDocumentParser.parseBytes(
                            bytes = sharedText.toByteArray(Charsets.UTF_8),
                            fileName = sharedSubject,
                            mimeType = intent.type
                        )
                        if (parsed != null) {
                            appContainer.incomingShareController.submit(
                                title = sharedSubject?.takeIf { it.isNotBlank() } ?: parsed.title,
                                body = parsed.body
                            )
                        } else {
                            appContainer.incomingShareController.submit(
                                title = sharedSubject,
                                body = sharedText
                            )
                        }
                    }
                }
            }

            Intent.ACTION_VIEW -> {
                val dataUri = intent.data ?: return
                importFromUri(dataUri)
            }
        }
    }

    private fun importFromUri(uri: Uri, fallbackTitle: String? = null) {
        lifecycleScope.launch {
            // Only content URIs: a file path could point at this app's own private data.
            val parsed = if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
                ScriptDocumentParser.parseUri(this@MainActivity, uri)
            } else {
                null
            }
            if (parsed == null) {
                Toast.makeText(this@MainActivity, R.string.import_failed, Toast.LENGTH_LONG).show()
                return@launch
            }
            appContainer.incomingShareController.submit(
                title = parsed.title.ifBlank { fallbackTitle.orEmpty() },
                body = parsed.body
            )
        }
    }
}

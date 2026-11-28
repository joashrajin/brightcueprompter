package com.brightcue.teleprompter.ui.prompter

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class RemoteAction {
    PLAY_PAUSE,
    VOLUME_UP,
    VOLUME_DOWN,
    RESET
}

/**
 * Intercepts hardware volume buttons and Bluetooth clicker/media keys only while
 * the teleprompter stage is active on screen.
 */
class HardwareRemoteController {

    @Volatile
    var isPrompterActive: Boolean = false

    private val _events = MutableSharedFlow<RemoteAction>(extraBufferCapacity = 8)
    val events: SharedFlow<RemoteAction> = _events.asSharedFlow()

    fun shouldInterceptKeyCode(keyCode: Int): Boolean {
        if (!isPrompterActive) return false
        return mapKeyCode(keyCode) != null
    }

    fun dispatchKeyCode(keyCode: Int, repeatCount: Int = 0): Boolean {
        if (!isPrompterActive) return false
        val action = mapKeyCode(keyCode) ?: return false
        if (repeatCount > 0 && (action == RemoteAction.PLAY_PAUSE || action == RemoteAction.RESET)) {
            return true
        }
        _events.tryEmit(action)
        return true
    }

    private fun mapKeyCode(keyCode: Int): RemoteAction? {
        return when (keyCode) {
            KEYCODE_VOLUME_UP -> RemoteAction.VOLUME_UP
            KEYCODE_VOLUME_DOWN -> RemoteAction.VOLUME_DOWN
            KEYCODE_MEDIA_PLAY_PAUSE,
            KEYCODE_SPACE,
            KEYCODE_ENTER,
            KEYCODE_DPAD_CENTER -> RemoteAction.PLAY_PAUSE
            KEYCODE_MEDIA_PREVIOUS,
            KEYCODE_R -> RemoteAction.RESET
            else -> null
        }
    }

    companion object {
        const val KEYCODE_DPAD_CENTER = 23
        const val KEYCODE_VOLUME_UP = 24
        const val KEYCODE_VOLUME_DOWN = 25
        const val KEYCODE_R = 46
        const val KEYCODE_SPACE = 62
        const val KEYCODE_ENTER = 66
        const val KEYCODE_MEDIA_PLAY_PAUSE = 85
        const val KEYCODE_MEDIA_PREVIOUS = 88
    }
}

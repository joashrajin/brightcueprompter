package com.brightcue.teleprompter.ui.prompter

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareRemoteControllerTest {

    @Test
    fun `keys are ignored when prompter is inactive`() {
        val controller = HardwareRemoteController()
        controller.isPrompterActive = false

        assertFalse(controller.dispatchKeyCode(HardwareRemoteController.KEYCODE_VOLUME_UP))
        assertFalse(controller.dispatchKeyCode(HardwareRemoteController.KEYCODE_SPACE))
        assertFalse(controller.shouldInterceptKeyCode(HardwareRemoteController.KEYCODE_VOLUME_DOWN))
    }

    @Test
    fun `prompter active intercepts volume and clicker keys and ignores repeats on toggles`() = runTest {
        val controller = HardwareRemoteController()
        controller.isPrompterActive = true

        val emitted = mutableListOf<RemoteAction>()
        val job = launch {
            controller.events.collect { emitted += it }
        }
        // Let collector start
        testScheduler.advanceUntilIdle()

        assertTrue(controller.dispatchKeyCode(HardwareRemoteController.KEYCODE_VOLUME_UP, repeatCount = 0))
        assertTrue(controller.dispatchKeyCode(HardwareRemoteController.KEYCODE_VOLUME_DOWN, repeatCount = 1))
        assertTrue(controller.dispatchKeyCode(HardwareRemoteController.KEYCODE_MEDIA_PLAY_PAUSE, repeatCount = 0))
        // Repeated hold on PLAY_PAUSE is consumed without re-emitting
        assertTrue(controller.dispatchKeyCode(HardwareRemoteController.KEYCODE_MEDIA_PLAY_PAUSE, repeatCount = 1))
        assertTrue(controller.dispatchKeyCode(HardwareRemoteController.KEYCODE_R, repeatCount = 0))
        assertFalse(controller.dispatchKeyCode(999, repeatCount = 0))

        testScheduler.advanceUntilIdle()
        job.cancel()

        assertEquals(
            listOf(
                RemoteAction.VOLUME_UP,
                RemoteAction.VOLUME_DOWN,
                RemoteAction.PLAY_PAUSE,
                RemoteAction.RESET
            ),
            emitted
        )
    }
}

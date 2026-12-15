package com.brightcue.teleprompter.data

import com.brightcue.teleprompter.data.model.ModeStageProfile
import com.brightcue.teleprompter.data.model.PrompterSettings
import com.brightcue.teleprompter.data.model.StageMode
import com.brightcue.teleprompter.data.model.StageModeDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StageModeProfileTest {

    @Test
    fun resolveMode_autoSelectsHandheldOnPhoneAndLecternOnTablet() {
        assertEquals(
            StageMode.HANDHELD,
            StageModeDefaults.resolveMode(StageMode.AUTO, smallestWidthDp = 392)
        )
        assertEquals(
            StageMode.LECTERN,
            StageModeDefaults.resolveMode(StageMode.AUTO, smallestWidthDp = 600)
        )
        assertEquals(
            StageMode.LECTERN,
            StageModeDefaults.resolveMode(StageMode.AUTO, smallestWidthDp = 800)
        )
        // Wide foldables/tablets where viewport min side >= 600dp also resolve to Lectern
        assertEquals(
            StageMode.LECTERN,
            StageModeDefaults.resolveMode(
                preferred = StageMode.AUTO,
                smallestWidthDp = 411,
                viewportMinSideDp = 640f
            )
        )
    }

    @Test
    fun resolveMode_honorsExplicitOverrides() {
        assertEquals(
            StageMode.CAMERA_RIG,
            StageModeDefaults.resolveMode(StageMode.CAMERA_RIG, smallestWidthDp = 800)
        )
        assertEquals(
            StageMode.LECTERN,
            StageModeDefaults.resolveMode(StageMode.LECTERN, smallestWidthDp = 360)
        )
        assertEquals(
            StageMode.HANDHELD,
            StageModeDefaults.resolveMode(StageMode.HANDHELD, smallestWidthDp = 820)
        )
    }

    @Test
    fun defaultProfiles_matchSpeechAndDeviceErgonomics() {
        assertTrue(StageModeDefaults.lectern.fontSizeSp > StageModeDefaults.handheld.fontSizeSp)
        assertEquals(0, StageModeDefaults.handheld.countdownSeconds)
        assertEquals(0, StageModeDefaults.lectern.countdownSeconds)
        assertEquals(3, StageModeDefaults.cameraRig.countdownSeconds)
        assertTrue(StageModeDefaults.cameraRig.eyeLineFraction < StageModeDefaults.handheld.eyeLineFraction)
    }

    @Test
    fun prompterSettings_profileForIsolatesEachMode() {
        val customCamera = ModeStageProfile(
            fontSizeSp = 44f,
            lineHeightMultiplier = 1.45f,
            horizontalMarginDp = 32f,
            eyeLineFraction = 0.22f,
            countdownSeconds = 5,
            mirrorHorizontal = true
        )
        val settings = PrompterSettings(cameraRigProfile = customCamera)

        assertEquals(customCamera, settings.profileFor(StageMode.CAMERA_RIG))
        assertEquals(false, settings.profileFor(StageMode.LECTERN).mirrorHorizontal)
        assertEquals(false, settings.profileFor(StageMode.HANDHELD).mirrorHorizontal)
    }
}

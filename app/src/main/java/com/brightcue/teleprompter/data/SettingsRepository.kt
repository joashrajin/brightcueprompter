package com.brightcue.teleprompter.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.brightcue.teleprompter.data.model.ModeStageProfile
import com.brightcue.teleprompter.data.model.PrompterSettings
import com.brightcue.teleprompter.data.model.StageMode
import com.brightcue.teleprompter.data.model.StageModeDefaults
import com.brightcue.teleprompter.data.model.TrackingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "brightcue_settings"
)

class SettingsRepository(private val context: Context) {

    private class ModeKeys(prefix: String) {
        val fontSizeSp = floatPreferencesKey("${prefix}_font_size_sp")
        val lineHeight = floatPreferencesKey("${prefix}_line_height")
        val marginDp = floatPreferencesKey("${prefix}_margin_dp")
        val eyeLineFraction = floatPreferencesKey("${prefix}_eye_line_fraction")
        val countdownSeconds = intPreferencesKey("${prefix}_countdown_seconds")
        val mirrorHorizontal = booleanPreferencesKey("${prefix}_mirror_horizontal")
    }

    private object Keys {
        val STAGE_MODE = stringPreferencesKey("stage_mode")
        val TARGET_DURATION_MINUTES = intPreferencesKey("target_duration_minutes")
        val SCROLL_WPM = intPreferencesKey("scroll_wpm")
        val USE_SERIF_FONT = booleanPreferencesKey("use_serif_font")
        val TRACKING_MODE = stringPreferencesKey("tracking_mode")
        val LEGACY_MIRROR_HORIZONTAL = booleanPreferencesKey("mirror_horizontal")

        val handheld = ModeKeys("handheld")
        val lectern = ModeKeys("lectern")
        val cameraRig = ModeKeys("camera_rig")
    }

    val settings: Flow<PrompterSettings> = context.settingsDataStore.data.map { prefs ->
        val defaults = PrompterSettings()
        val trackingMode = prefs[Keys.TRACKING_MODE]?.let { raw ->
            runCatching { TrackingMode.valueOf(raw) }.getOrNull()
        } ?: defaults.trackingMode

        val stageMode = prefs[Keys.STAGE_MODE]?.let { raw ->
            runCatching { StageMode.valueOf(raw) }.getOrNull()
        } ?: defaults.stageMode

        PrompterSettings(
            stageMode = stageMode,
            handheldProfile = readModeProfile(
                prefs = prefs,
                keys = Keys.handheld,
                defaults = StageModeDefaults.handheld
            ),
            lecternProfile = readModeProfile(
                prefs = prefs,
                keys = Keys.lectern,
                defaults = StageModeDefaults.lectern
            ),
            cameraRigProfile = readModeProfile(
                prefs = prefs,
                keys = Keys.cameraRig,
                defaults = StageModeDefaults.cameraRig,
                legacyMirrorFallback = prefs[Keys.LEGACY_MIRROR_HORIZONTAL]
            ),
            scrollWpm = (prefs[Keys.SCROLL_WPM] ?: defaults.scrollWpm)
                .coerceIn(PrompterSettings.MIN_WPM, PrompterSettings.MAX_WPM),
            useSerifFont = prefs[Keys.USE_SERIF_FONT] ?: defaults.useSerifFont,
            trackingMode = trackingMode,
            targetDurationMinutes = (prefs[Keys.TARGET_DURATION_MINUTES] ?: defaults.targetDurationMinutes)
                .coerceIn(0, PrompterSettings.MAX_TARGET_MINUTES)
        )
    }

    suspend fun updateStageMode(mode: StageMode) {
        context.settingsDataStore.edit { it[Keys.STAGE_MODE] = mode.name }
    }

    suspend fun updateTargetDurationMinutes(minutes: Int) {
        context.settingsDataStore.edit {
            it[Keys.TARGET_DURATION_MINUTES] = minutes.coerceIn(0, PrompterSettings.MAX_TARGET_MINUTES)
        }
    }

    suspend fun updateFontSize(mode: StageMode, fontSizeSp: Float) {
        editModeKeys(mode) { prefs, keys ->
            prefs[keys.fontSizeSp] = fontSizeSp.coerceIn(
                PrompterSettings.MIN_FONT_SIZE_SP,
                PrompterSettings.MAX_FONT_SIZE_SP
            )
        }
    }

    suspend fun updateLineHeight(mode: StageMode, multiplier: Float) {
        editModeKeys(mode) { prefs, keys ->
            prefs[keys.lineHeight] = multiplier.coerceIn(
                PrompterSettings.MIN_LINE_HEIGHT,
                PrompterSettings.MAX_LINE_HEIGHT
            )
        }
    }

    suspend fun updateHorizontalMargin(mode: StageMode, marginDp: Float) {
        editModeKeys(mode) { prefs, keys ->
            prefs[keys.marginDp] = marginDp.coerceIn(
                PrompterSettings.MIN_MARGIN_DP,
                PrompterSettings.MAX_MARGIN_DP
            )
        }
    }

    suspend fun updateEyeLineFraction(mode: StageMode, fraction: Float) {
        editModeKeys(mode) { prefs, keys ->
            prefs[keys.eyeLineFraction] = fraction.coerceIn(0.18f, 0.55f)
        }
    }

    suspend fun updateCountdownSeconds(mode: StageMode, seconds: Int) {
        editModeKeys(mode) { prefs, keys ->
            prefs[keys.countdownSeconds] = seconds.coerceIn(0, 10)
        }
    }

    suspend fun updateMirrorHorizontal(mode: StageMode, enabled: Boolean) {
        editModeKeys(mode) { prefs, keys ->
            prefs[keys.mirrorHorizontal] = enabled
        }
    }

    suspend fun resetModeProfile(mode: StageMode) {
        editModeKeys(mode) { prefs, keys ->
            prefs.remove(keys.fontSizeSp)
            prefs.remove(keys.lineHeight)
            prefs.remove(keys.marginDp)
            prefs.remove(keys.eyeLineFraction)
            prefs.remove(keys.countdownSeconds)
            prefs.remove(keys.mirrorHorizontal)
            if (normalizeProfileMode(mode) == StageMode.CAMERA_RIG) {
                prefs.remove(Keys.LEGACY_MIRROR_HORIZONTAL)
            }
        }
    }

    suspend fun updateScrollWpm(wpm: Int) {
        context.settingsDataStore.edit {
            it[Keys.SCROLL_WPM] = wpm.coerceIn(PrompterSettings.MIN_WPM, PrompterSettings.MAX_WPM)
        }
    }

    suspend fun updateUseSerifFont(useSerif: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_SERIF_FONT] = useSerif }
    }

    suspend fun updateTrackingMode(mode: TrackingMode) {
        context.settingsDataStore.edit { it[Keys.TRACKING_MODE] = mode.name }
    }

    private suspend inline fun editModeKeys(
        mode: StageMode,
        crossinline block: (MutablePreferences, ModeKeys) -> Unit
    ) {
        val keys = keysFor(mode)
        context.settingsDataStore.edit { prefs ->
            block(prefs, keys)
        }
    }

    private fun keysFor(mode: StageMode): ModeKeys = when (normalizeProfileMode(mode)) {
        StageMode.HANDHELD, StageMode.AUTO -> Keys.handheld
        StageMode.LECTERN -> Keys.lectern
        StageMode.CAMERA_RIG -> Keys.cameraRig
    }

    private fun normalizeProfileMode(mode: StageMode): StageMode =
        if (mode == StageMode.AUTO) StageMode.HANDHELD else mode

    private fun readModeProfile(
        prefs: Preferences,
        keys: ModeKeys,
        defaults: ModeStageProfile,
        legacyMirrorFallback: Boolean? = null
    ): ModeStageProfile {
        val mirror = prefs[keys.mirrorHorizontal] ?: legacyMirrorFallback ?: defaults.mirrorHorizontal
        return ModeStageProfile(
            fontSizeSp = (prefs[keys.fontSizeSp] ?: defaults.fontSizeSp)
                .coerceIn(PrompterSettings.MIN_FONT_SIZE_SP, PrompterSettings.MAX_FONT_SIZE_SP),
            lineHeightMultiplier = (prefs[keys.lineHeight] ?: defaults.lineHeightMultiplier)
                .coerceIn(PrompterSettings.MIN_LINE_HEIGHT, PrompterSettings.MAX_LINE_HEIGHT),
            horizontalMarginDp = (prefs[keys.marginDp] ?: defaults.horizontalMarginDp)
                .coerceIn(PrompterSettings.MIN_MARGIN_DP, PrompterSettings.MAX_MARGIN_DP),
            eyeLineFraction = (prefs[keys.eyeLineFraction] ?: defaults.eyeLineFraction)
                .coerceIn(0.18f, 0.55f),
            countdownSeconds = (prefs[keys.countdownSeconds] ?: defaults.countdownSeconds)
                .coerceIn(0, 10),
            mirrorHorizontal = mirror
        )
    }
}

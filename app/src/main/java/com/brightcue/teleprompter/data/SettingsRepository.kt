package com.brightcue.teleprompter.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.brightcue.teleprompter.data.model.PrompterSettings
import com.brightcue.teleprompter.data.model.TrackingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "brightcue_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val MARGIN_DP = floatPreferencesKey("margin_dp")
        val SCROLL_WPM = intPreferencesKey("scroll_wpm")
        val EYE_LINE_FRACTION = floatPreferencesKey("eye_line_fraction")
        val MIRROR_HORIZONTAL = booleanPreferencesKey("mirror_horizontal")
        val COUNTDOWN_SECONDS = intPreferencesKey("countdown_seconds")
        val USE_SERIF_FONT = booleanPreferencesKey("use_serif_font")
        val TRACKING_MODE = stringPreferencesKey("tracking_mode")
    }

    val settings: Flow<PrompterSettings> = context.settingsDataStore.data.map { prefs ->
        val defaults = PrompterSettings()
        val mode = prefs[Keys.TRACKING_MODE]?.let { raw ->
            runCatching { TrackingMode.valueOf(raw) }.getOrNull()
        } ?: defaults.trackingMode

        PrompterSettings(
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: defaults.fontSizeSp)
                .coerceIn(PrompterSettings.MIN_FONT_SIZE_SP, PrompterSettings.MAX_FONT_SIZE_SP),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT] ?: defaults.lineHeightMultiplier)
                .coerceIn(PrompterSettings.MIN_LINE_HEIGHT, PrompterSettings.MAX_LINE_HEIGHT),
            horizontalMarginDp = (prefs[Keys.MARGIN_DP] ?: defaults.horizontalMarginDp)
                .coerceIn(PrompterSettings.MIN_MARGIN_DP, PrompterSettings.MAX_MARGIN_DP),
            scrollWpm = (prefs[Keys.SCROLL_WPM] ?: defaults.scrollWpm)
                .coerceIn(PrompterSettings.MIN_WPM, PrompterSettings.MAX_WPM),
            eyeLineFraction = (prefs[Keys.EYE_LINE_FRACTION] ?: defaults.eyeLineFraction)
                .coerceIn(0.18f, 0.55f),
            mirrorHorizontal = prefs[Keys.MIRROR_HORIZONTAL] ?: defaults.mirrorHorizontal,
            countdownSeconds = prefs[Keys.COUNTDOWN_SECONDS] ?: defaults.countdownSeconds,
            useSerifFont = prefs[Keys.USE_SERIF_FONT] ?: defaults.useSerifFont,
            trackingMode = mode
        )
    }

    suspend fun updateFontSize(fontSizeSp: Float) {
        context.settingsDataStore.edit {
            it[Keys.FONT_SIZE_SP] = fontSizeSp.coerceIn(
                PrompterSettings.MIN_FONT_SIZE_SP,
                PrompterSettings.MAX_FONT_SIZE_SP
            )
        }
    }

    suspend fun updateLineHeight(multiplier: Float) {
        context.settingsDataStore.edit {
            it[Keys.LINE_HEIGHT] = multiplier.coerceIn(
                PrompterSettings.MIN_LINE_HEIGHT,
                PrompterSettings.MAX_LINE_HEIGHT
            )
        }
    }

    suspend fun updateHorizontalMargin(marginDp: Float) {
        context.settingsDataStore.edit {
            it[Keys.MARGIN_DP] = marginDp.coerceIn(
                PrompterSettings.MIN_MARGIN_DP,
                PrompterSettings.MAX_MARGIN_DP
            )
        }
    }

    suspend fun updateScrollWpm(wpm: Int) {
        context.settingsDataStore.edit {
            it[Keys.SCROLL_WPM] = wpm.coerceIn(PrompterSettings.MIN_WPM, PrompterSettings.MAX_WPM)
        }
    }

    suspend fun updateEyeLineFraction(fraction: Float) {
        context.settingsDataStore.edit {
            it[Keys.EYE_LINE_FRACTION] = fraction.coerceIn(0.18f, 0.55f)
        }
    }

    suspend fun updateMirrorHorizontal(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.MIRROR_HORIZONTAL] = enabled }
    }

    suspend fun updateCountdownSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.COUNTDOWN_SECONDS] = seconds.coerceIn(0, 10) }
    }

    suspend fun updateUseSerifFont(useSerif: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_SERIF_FONT] = useSerif }
    }

    suspend fun updateTrackingMode(mode: TrackingMode) {
        context.settingsDataStore.edit { it[Keys.TRACKING_MODE] = mode.name }
    }
}

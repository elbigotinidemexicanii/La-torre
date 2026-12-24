package com.example.data

import android.content.Context
import android.content.SharedPreferences

enum class AspectRatioMode(val label: String) {
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

enum class VisualFilterMode(val label: String) {
    NORMAL("Normal"),
    BLACK_AND_WHITE("Blanco y Negro"),
    SEPIA("Sepia"),
}

data class GameSettings(
    val micEnabled: Boolean = true,
    val micSensitivity: Float = 0.6f,
    val masterVolume: Float = 0.85f,
    val hapticsEnabled: Boolean = true,
    val aspectRatio: AspectRatioMode = AspectRatioMode.RATIO_16_9,
    val visualFilter: VisualFilterMode = VisualFilterMode.NORMAL,
    val vhsEffect: Boolean = false,
    val filmGrain: Boolean = true,
    val checkpointFloor: Int = -1,
    val hasSlippersCheckpoint: Boolean = false,
    val hasCoatCheckpoint: Boolean = false,
)

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("la_torre_prefs", Context.MODE_PRIVATE)

    fun load(): GameSettings {
        val ratioName = prefs.getString(KEY_ASPECT, AspectRatioMode.RATIO_16_9.name)
        val filterName = prefs.getString(KEY_FILTER, VisualFilterMode.NORMAL.name)
        return GameSettings(
            micEnabled = prefs.getBoolean(KEY_MIC_ENABLED, true),
            micSensitivity = prefs.getFloat(KEY_MIC_SENS, 0.6f).coerceIn(0.1f, 1.0f),
            masterVolume = prefs.getFloat(KEY_VOLUME, 0.85f).coerceIn(0f, 1.0f),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            aspectRatio = AspectRatioMode.entries.firstOrNull { it.name == ratioName }
                ?: AspectRatioMode.RATIO_16_9,
            visualFilter = VisualFilterMode.entries.firstOrNull { it.name == filterName }
                ?: VisualFilterMode.NORMAL,
            vhsEffect = prefs.getBoolean(KEY_VHS, false),
            filmGrain = prefs.getBoolean(KEY_GRAIN, true),
            checkpointFloor = prefs.getInt(KEY_CHECKPOINT_FLOOR, -1),
            hasSlippersCheckpoint = prefs.getBoolean(KEY_CHECKPOINT_SLIPPERS, false),
            hasCoatCheckpoint = prefs.getBoolean(KEY_CHECKPOINT_COAT, false),
        )
    }

    fun save(settings: GameSettings) {
        prefs.edit()
            .putBoolean(KEY_MIC_ENABLED, settings.micEnabled)
            .putFloat(KEY_MIC_SENS, settings.micSensitivity)
            .putFloat(KEY_VOLUME, settings.masterVolume)
            .putBoolean(KEY_HAPTICS, settings.hapticsEnabled)
            .putString(KEY_ASPECT, settings.aspectRatio.name)
            .putString(KEY_FILTER, settings.visualFilter.name)
            .putBoolean(KEY_VHS, settings.vhsEffect)
            .putBoolean(KEY_GRAIN, settings.filmGrain)
            .putInt(KEY_CHECKPOINT_FLOOR, settings.checkpointFloor)
            .putBoolean(KEY_CHECKPOINT_SLIPPERS, settings.hasSlippersCheckpoint)
            .putBoolean(KEY_CHECKPOINT_COAT, settings.hasCoatCheckpoint)
            .apply()
    }

    fun saveCheckpoint(floorIndex: Int, hasSlippers: Boolean, hasCoat: Boolean) {
        prefs.edit()
            .putInt(KEY_CHECKPOINT_FLOOR, floorIndex)
            .putBoolean(KEY_CHECKPOINT_SLIPPERS, hasSlippers)
            .putBoolean(KEY_CHECKPOINT_COAT, hasCoat)
            .apply()
    }

    companion object {
        private const val KEY_MIC_ENABLED = "mic_enabled"
        private const val KEY_MIC_SENS = "mic_sensitivity"
        private const val KEY_VOLUME = "master_volume"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_ASPECT = "aspect_ratio"
        private const val KEY_FILTER = "visual_filter"
        private const val KEY_VHS = "vhs_effect"
        private const val KEY_GRAIN = "film_grain"
        private const val KEY_CHECKPOINT_FLOOR = "checkpoint_floor"
        private const val KEY_CHECKPOINT_SLIPPERS = "checkpoint_slippers"
        private const val KEY_CHECKPOINT_COAT = "checkpoint_coat"
    }
}

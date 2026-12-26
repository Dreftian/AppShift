package com.talma.inventario.ui.settings

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val code: String) {
    SPANISH("es"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SPANISH
    }
}

enum class AppThemeMode(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromCode(code: String?): AppThemeMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SYSTEM
    }
}

data class DisplaySettings(
    val fontScale: Float = 1.0f,
    val uiScale: Float = 1.0f,
    val listColumns: Int = 1,
    val compactDensity: Boolean = false,
)

val LocalDisplaySettings = staticCompositionLocalOf { DisplaySettings() }

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.SPANISH.code)))
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _themeMode = MutableStateFlow(AppThemeMode.fromCode(prefs.getString(KEY_THEME, AppThemeMode.SYSTEM.code)))
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _fontScale = MutableStateFlow(prefs.getFloat(KEY_FONT_SCALE, 1.0f).coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE))
    val fontScale: StateFlow<Float> = _fontScale.asStateFlow()

    private val _uiScale = MutableStateFlow(prefs.getFloat(KEY_UI_SCALE, 1.0f).coerceIn(MIN_UI_SCALE, MAX_UI_SCALE))
    val uiScale: StateFlow<Float> = _uiScale.asStateFlow()

    private val _listColumns = MutableStateFlow(prefs.getInt(KEY_LIST_COLUMNS, 1).coerceIn(1, 2))
    val listColumns: StateFlow<Int> = _listColumns.asStateFlow()

    private val _compactDensity = MutableStateFlow(prefs.getBoolean(KEY_COMPACT_DENSITY, false))
    val compactDensity: StateFlow<Boolean> = _compactDensity.asStateFlow()

    private val _autoCheckUpdates = MutableStateFlow(prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true))
    val autoCheckUpdates: StateFlow<Boolean> = _autoCheckUpdates.asStateFlow()

    val lastUpdateCheckMillis: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _language.value = language
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.code).apply()
        _themeMode.value = mode
    }

    fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
        prefs.edit().putFloat(KEY_FONT_SCALE, clamped).apply()
        _fontScale.value = clamped
    }

    fun setUiScale(scale: Float) {
        val clamped = scale.coerceIn(MIN_UI_SCALE, MAX_UI_SCALE)
        prefs.edit().putFloat(KEY_UI_SCALE, clamped).apply()
        _uiScale.value = clamped
    }

    fun setListColumns(columns: Int) {
        val clamped = columns.coerceIn(1, 2)
        prefs.edit().putInt(KEY_LIST_COLUMNS, clamped).apply()
        _listColumns.value = clamped
    }

    fun setCompactDensity(compact: Boolean) {
        prefs.edit().putBoolean(KEY_COMPACT_DENSITY, compact).apply()
        _compactDensity.value = compact
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, enabled).apply()
        _autoCheckUpdates.value = enabled
    }

    fun markUpdateCheckedNow(nowMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, nowMillis).apply()
    }

    fun resetDisplaySettings() {
        prefs.edit()
            .putFloat(KEY_FONT_SCALE, 1.0f)
            .putFloat(KEY_UI_SCALE, 1.0f)
            .putInt(KEY_LIST_COLUMNS, 1)
            .putBoolean(KEY_COMPACT_DENSITY, false)
            .apply()
        _fontScale.value = 1.0f
        _uiScale.value = 1.0f
        _listColumns.value = 1
        _compactDensity.value = false
    }

    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.30f
        const val MIN_UI_SCALE = 0.88f
        const val MAX_UI_SCALE = 1.12f

        private const val PREFS_NAME = "app_sheet_prefs"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_THEME = "app_theme_mode"
        private const val KEY_FONT_SCALE = "app_font_scale"
        private const val KEY_UI_SCALE = "app_ui_scale"
        private const val KEY_LIST_COLUMNS = "app_list_columns"
        private const val KEY_COMPACT_DENSITY = "app_compact_density"
        private const val KEY_AUTO_CHECK_UPDATES = "app_auto_check_updates"
        private const val KEY_LAST_UPDATE_CHECK = "app_last_update_check"
    }
}

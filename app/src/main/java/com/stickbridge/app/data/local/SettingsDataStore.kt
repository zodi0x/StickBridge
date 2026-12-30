package com.stickbridge.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stickbridge.app.domain.model.AppSettings
import com.stickbridge.app.domain.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "stickbridge_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val OLED_MODE = booleanPreferencesKey("oled_mode")
        val IDLE_WAVE_MOTION = booleanPreferencesKey("idle_wave_motion")
        val EXPRESSIVE_TRANSITIONS = booleanPreferencesKey("expressive_transitions")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val DEFAULT_PUBLISHER = stringPreferencesKey("default_publisher")
        val DEFAULT_WHATSAPP_PACKAGE = stringPreferencesKey("default_whatsapp_package")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        } ?: AppThemeMode.DARK
        AppSettings(
            themeMode = theme,
            dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: true,
            oledMode = prefs[Keys.OLED_MODE] ?: false,
            idleWaveMotion = prefs[Keys.IDLE_WAVE_MOTION] ?: true,
            expressiveTransitions = prefs[Keys.EXPRESSIVE_TRANSITIONS] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            defaultPublisher = prefs[Keys.DEFAULT_PUBLISHER] ?: "StickBridge",
            defaultWhatsAppPackage = prefs[Keys.DEFAULT_WHATSAPP_PACKAGE] ?: "com.whatsapp",
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DYNAMIC_COLORS] = enabled }
    }

    suspend fun setOledMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.OLED_MODE] = enabled }
    }

    suspend fun setIdleWaveMotion(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.IDLE_WAVE_MOTION] = enabled }
    }

    suspend fun setExpressiveTransitions(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.EXPRESSIVE_TRANSITIONS] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setDefaultPublisher(publisher: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_PUBLISHER] = publisher.trim().ifBlank { "StickBridge" } }
    }

    suspend fun setDefaultWhatsAppPackage(packageName: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_WHATSAPP_PACKAGE] = packageName }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }
}

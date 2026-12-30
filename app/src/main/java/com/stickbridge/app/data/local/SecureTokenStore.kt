package com.stickbridge.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores the user's optional Telegram BotFather token using EncryptedSharedPreferences
 * backed by the Android Keystore.
 */
class SecureTokenStore(context: Context) {

    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    private val _hasToken = MutableStateFlow(getToken().isNotBlank())
    val hasToken: StateFlow<Boolean> = _hasToken.asStateFlow()

    fun getToken(): String = prefs.getString(KEY_BOT_TOKEN, "")?.trim().orEmpty()

    fun saveToken(token: String) {
        val cleaned = token.trim()
        prefs.edit().putString(KEY_BOT_TOKEN, cleaned).apply()
        _hasToken.value = cleaned.isNotBlank()
    }

    fun clearToken() {
        prefs.edit().remove(KEY_BOT_TOKEN).apply()
        _hasToken.value = false
    }

    fun getLastUpdateOffset(): Long = prefs.getLong(KEY_LAST_UPDATE_OFFSET, 0L)

    fun saveLastUpdateOffset(offset: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_OFFSET, offset).apply()
    }

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                PREFS_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            // Fallback in case Keystore is unavailable on an emulator or corrupted backup
            context.getSharedPreferences("${PREFS_FILE}_fallback", Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val PREFS_FILE = "stickbridge_secure_prefs"
        private const val KEY_BOT_TOKEN = "telegram_bot_token"
        private const val KEY_LAST_UPDATE_OFFSET = "telegram_last_update_offset"
    }
}

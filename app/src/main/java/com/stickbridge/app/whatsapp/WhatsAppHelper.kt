package com.stickbridge.app.whatsapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.stickbridge.app.BuildConfig

enum class WhatsAppTarget(val packageName: String, val displayName: String) {
    WHATSAPP("com.whatsapp", "WhatsApp"),
    WHATSAPP_BUSINESS("com.whatsapp.w4b", "WhatsApp Business")
}

sealed class WhatsAppAddResult {
    data object Added : WhatsAppAddResult()
    data class ValidationError(val message: String) : WhatsAppAddResult()
    data object Cancelled : WhatsAppAddResult()
}

object WhatsAppHelper {

    const val ACTION_ENABLE_STICKER_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
    const val EXTRA_STICKER_PACK_ID = "sticker_pack_id"
    const val EXTRA_STICKER_PACK_AUTHORITY = "sticker_pack_authority"
    const val EXTRA_STICKER_PACK_NAME = "sticker_pack_name"
    const val EXTRA_VALIDATION_ERROR = "validation_error"

    fun isInstalled(context: Context, target: WhatsAppTarget): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    target.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(target.packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Checks if a sticker pack is actually whitelisted/added in the given WhatsApp client.
     */
    fun isPackAdded(context: Context, target: WhatsAppTarget, identifier: String): Boolean {
        if (!isInstalled(context, target)) return false
        return try {
            val uri = Uri.Builder()
                .scheme("content")
                .authority("${target.packageName}.provider.sticker_whitelist_check")
                .appendPath("is_whitelisted")
                .appendQueryParameter("authority", BuildConfig.CONTENT_PROVIDER_AUTHORITY)
                .appendQueryParameter("identifier", identifier)
                .build()

            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val col = cursor.getColumnIndex("result")
                    if (col >= 0) cursor.getInt(col) == 1 else false
                } else {
                    false
                }
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Returns true if the pack is confirmed present in either WhatsApp or WhatsApp Business.
     */
    fun isPackAddedAnywhere(context: Context, identifier: String): Boolean {
        return WhatsAppTarget.entries.any { target -> isPackAdded(context, target, identifier) }
    }

    /**
     * Builds the official intent to add or update a sticker pack in WhatsApp / WhatsApp Business.
     * MUST be launched with ActivityResultLauncher / startActivityForResult so WhatsApp receives
     * a valid calling package and returns RESULT_OK or a validation_error extra.
     */
    fun createAddPackIntent(
        identifier: String,
        packName: String,
        target: WhatsAppTarget
    ): Intent {
        return Intent(ACTION_ENABLE_STICKER_PACK).apply {
            putExtra(EXTRA_STICKER_PACK_ID, identifier)
            putExtra(EXTRA_STICKER_PACK_AUTHORITY, BuildConfig.CONTENT_PROVIDER_AUTHORITY)
            putExtra(EXTRA_STICKER_PACK_NAME, packName)
            setPackage(target.packageName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun canResolveAddPackIntent(context: Context, intent: Intent): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(0)
            ) != null
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, 0) != null
        }
    }

    /**
     * Parses the ActivityResult returned by WhatsApp's ENABLE_STICKER_PACK activity.
     */
    fun parseResult(resultCode: Int, data: Intent?): WhatsAppAddResult {
        val validationError = data?.getStringExtra(EXTRA_VALIDATION_ERROR)?.trim()
        return when {
            resultCode == Activity.RESULT_OK -> WhatsAppAddResult.Added
            !validationError.isNullOrBlank() -> WhatsAppAddResult.ValidationError(validationError)
            else -> WhatsAppAddResult.Cancelled
        }
    }
}

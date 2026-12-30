package com.stickbridge.app.whatsapp

import android.content.ActivityNotFoundException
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

object WhatsAppHelper {

    const val ACTION_ENABLE_STICKER_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"
    const val EXTRA_STICKER_PACK_ID = "sticker_pack_id"
    const val EXTRA_STICKER_PACK_AUTHORITY = "sticker_pack_authority"
    const val EXTRA_STICKER_PACK_NAME = "sticker_pack_name"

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

    fun getInstalledTargets(context: Context): List<WhatsAppTarget> =
        WhatsAppTarget.entries.filter { isInstalled(context, it) }

    /**
     * Checks if a sticker pack is already whitelisted/added in the given WhatsApp client.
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
     * Builds the official intent to add or update a sticker pack in WhatsApp / WhatsApp Business.
     */
    fun createAddPackIntent(
        identifier: String,
        packName: String,
        target: WhatsAppTarget? = null
    ): Intent {
        return Intent(ACTION_ENABLE_STICKER_PACK).apply {
            putExtra(EXTRA_STICKER_PACK_ID, identifier)
            putExtra(EXTRA_STICKER_PACK_AUTHORITY, BuildConfig.CONTENT_PROVIDER_AUTHORITY)
            putExtra(EXTRA_STICKER_PACK_NAME, packName)
            if (target != null) {
                setPackage(target.packageName)
            }
        }
    }

    /**
     * Safely launches the WhatsApp add-pack intent, returning an error message if it fails.
     */
    fun launchAddPack(
        context: Context,
        identifier: String,
        packName: String,
        target: WhatsAppTarget
    ): Result<Unit> {
        return try {
            val intent = createAddPackIntent(identifier, packName, target)
            if (context !is android.app.Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(IllegalStateException("${target.displayName} is not installed on this device.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not open ${target.displayName}: ${e.message}", e))
        }
    }
}

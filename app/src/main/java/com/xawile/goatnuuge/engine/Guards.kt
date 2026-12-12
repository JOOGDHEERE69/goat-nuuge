package com.xawile.goatnuuge.engine

import android.Manifest
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/** What the app needs before Start, and while it runs (CLAUDE.md §6). */
enum class Need(val title: String, val why: String) {
    CALL("Phone calls", "To dial the eDahab exchange code for you."),
    PHONE_STATE("Phone state", "To see your SIMs and dial on the one you chose."),
    NOTIFICATIONS("Notifications", "To show the running notice with Stop, and to alert you at the daily limit."),
    ACCESSIBILITY("Accessibility service", "To read each eDahab pop-up, type your PIN and close it."),
}

object Guards {
    private const val XAWILE_PACKAGE = "com.nuugeliqe"

    fun hasCall(context: Context) = granted(context, Manifest.permission.CALL_PHONE)
    fun hasPhoneState(context: Context) = granted(context, Manifest.permission.READ_PHONE_STATE)

    fun hasNotifications(context: Context) =
        Build.VERSION.SDK_INT < 33 || granted(context, Manifest.permission.POST_NOTIFICATIONS)

    /** The accessibility service is switched on in Settings (and bound). */
    fun hasAccessibility(context: Context): Boolean =
        enabledServices(context).any {
            it.equals(ComponentName(context, UssdService::class.java).flattenToString(), ignoreCase = true) ||
                it.equals("${context.packageName}/.engine.UssdService", ignoreCase = true)
        }

    fun missing(context: Context): List<Need> = buildList {
        if (!hasCall(context)) add(Need.CALL)
        if (!hasPhoneState(context)) add(Need.PHONE_STATE)
        if (!hasNotifications(context)) add(Need.NOTIFICATIONS)
        if (!hasAccessibility(context)) add(Need.ACCESSIBILITY)
    }

    /** Xawile's accessibility service watches the same pop-ups. */
    fun xawileWatching(context: Context): Boolean =
        enabledServices(context).any { it.startsWith("$XAWILE_PACKAGE/") }

    fun isLocked(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true

    private fun enabledServices(context: Context): List<String> {
        val raw = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return emptyList()
        return raw.split(':').map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

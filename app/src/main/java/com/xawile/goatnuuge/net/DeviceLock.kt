package com.xawile.goatnuuge.net

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import org.json.JSONObject

/**
 * One account, one phone (`goat_devices` + `claim_goat_device()` in Supabase,
 * see supabase/migrations/2026-12-12-goat-devices.sql). The first phone that
 * signs in locks the account; any other phone is refused until an admin
 * deletes the account's row. Xawile system's own phone lock is separate.
 */
object DeviceLock {
    const val OTHER_PHONE_TEXT =
        "This account is already used on another phone. To move it to this phone, ask Xawile system support to release it."

    /**
     * This phone's ID: ANDROID_ID, which is fixed per phone and app signing
     * key, so it survives a reinstall or an update but changes on a factory
     * reset (the admin then releases the old lock).
     */
    @SuppressLint("HardwareIds") // the whole point: one ID per phone, used only for this lock
    fun deviceId(context: Context): String {
        val id = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        return "android:$id"
    }

    /** "Samsung SM-A155F": shown to the admin next to the lock. */
    fun deviceName(): String =
        "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(120)

    suspend fun claim(context: Context, token: String): Supabase.Response =
        Supabase.call(
            "POST", "/rest/v1/rpc/claim_goat_device",
            JSONObject().put("p_device_id", deviceId(context)).put("p_device_name", deviceName()),
            bearer = token,
        )

    /** The RPC answers the JSON string "ok" or "other_device". */
    fun isOtherDevice(r: Supabase.Response): Boolean = r.body.trim().trim('"') == "other_device"
}

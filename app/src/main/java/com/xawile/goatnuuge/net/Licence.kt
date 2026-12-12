package com.xawile.goatnuuge.net

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.xawile.goatnuuge.engine.LogWriter
import org.json.JSONArray
import java.io.IOException

/**
 * Access = the signed-in account has a `license_keys` row with
 * `is_active = true` and `expires_at` null or in the future. Row-level
 * security lets a customer read their own row; the server compares the date
 * (`expires_at.gt.now`), not the phone's clock.
 *
 * Read only: never `validate-license` or `license-status`, never a write to
 * `license_keys` — they tie the key to one phone and would disturb the
 * customer's Xawile phone.
 *
 * One account, one phone: every check first claims this phone
 * ([DeviceLock]). A phone that isn't the locked one is signed out.
 *
 * With no connection, the last good check counts for up to 24 h.
 */
object Licence {
    private const val PREFS = "goat_licence"
    private const val KEY_GOOD_WALL = "good_wall"
    private const val KEY_GOOD_ELAPSED = "good_elapsed"
    private const val KEY_GOOD_BOOT = "good_boot"
    private const val KEY_REFUSED = "refused_other_device"
    private const val OFFLINE_GRACE_MS = 24 * 60 * 60_000L

    data class Result(
        val allowed: Boolean,
        val signedOut: Boolean,
        val message: String,
        /** The account is locked to another phone; this one was signed out. */
        val otherDevice: Boolean = false,
    )

    suspend fun check(context: Context): Result {
        val session = Session.load(context) ?: return if (prefs(context).getBoolean(KEY_REFUSED, false)) {
            // Refused earlier (e.g. by the check while running): say why once more on the sign-in screen.
            prefs(context).edit().remove(KEY_REFUSED).apply()
            Result(allowed = false, signedOut = true, otherDevice = true, message = DeviceLock.OTHER_PHONE_TEXT)
        } else {
            Result(allowed = false, signedOut = true, message = "Signed out.")
        }
        return try {
            var token = Auth.accessToken(context) ?: return signedOut()
            var claim = DeviceLock.claim(context, token)
            if (claim.code == 401) {
                token = Auth.accessToken(context, forceRefresh = true) ?: return signedOut()
                claim = DeviceLock.claim(context, token)
            }
            when {
                claim.code == 401 -> return signedOut()
                !claim.ok -> return offline(context, "Device check error ${claim.code}")
                DeviceLock.isOtherDevice(claim) -> {
                    LogWriter.warn(context, "licence", "Account is locked to another phone: signed out here")
                    runCatching { Supabase.call("POST", "/auth/v1/logout?scope=local", bearer = token) }
                    Session.clear(context)
                    forget(context)
                    prefs(context).edit().putBoolean(KEY_REFUSED, true).apply()
                    return Result(
                        allowed = false, signedOut = true, otherDevice = true,
                        message = DeviceLock.OTHER_PHONE_TEXT,
                    )
                }
            }
            prefs(context).edit().remove(KEY_REFUSED).apply() // this phone holds the lock
            val r = query(session.userId, token)
            when {
                r.ok -> {
                    val rows = try {
                        JSONArray(r.body).length()
                    } catch (_: Exception) {
                        0
                    }
                    if (rows > 0) {
                        markGood(context)
                        Result(allowed = true, signedOut = false, message = "Licence active.")
                    } else {
                        forget(context)
                        LogWriter.warn(context, "licence", "No active licence for this account")
                        Result(
                            allowed = false, signedOut = false,
                            message = "This account has no active licence. Contact Xawile system to renew.",
                        )
                    }
                }
                r.code == 401 -> signedOut()
                else -> offline(context, "Licence server error ${r.code}")
            }
        } catch (_: IOException) {
            offline(context, "No connection")
        }
    }

    fun forget(context: Context) = prefs(context).edit().clear().apply()

    private suspend fun query(userId: String, token: String): Supabase.Response =
        Supabase.call(
            "GET",
            "/rest/v1/license_keys?select=id,expires_at&user_id=eq.$userId&is_active=is.true" +
                "&or=(expires_at.is.null,expires_at.gt.now)&limit=1",
            bearer = token,
        )

    private fun signedOut() = Result(allowed = false, signedOut = true, message = "Your session ended. Sign in again.")

    private fun offline(context: Context, why: String): Result {
        val p = prefs(context)
        val wall = p.getLong(KEY_GOOD_WALL, 0L)
        val elapsed = p.getLong(KEY_GOOD_ELAPSED, 0L)
        if (wall == 0L) return Result(false, false, "$why, and the licence was never checked. Connect to the internet.")
        // Same boot: the uptime clock can't be set back. After a reboot, the wall clock, never backwards.
        val sameBoot = bootCount(context) >= 0 && p.getInt(KEY_GOOD_BOOT, -2) == bootCount(context)
        val age = if (sameBoot) SystemClock.elapsedRealtime() - elapsed else System.currentTimeMillis() - wall
        val within = age in 0..OFFLINE_GRACE_MS && System.currentTimeMillis() >= wall
        return if (within) {
            Result(true, false, "$why: using the last licence check (${age / 3_600_000} h ago).")
        } else {
            Result(false, false, "$why, and the last licence check is over 24 h old. Connect to the internet.")
        }
    }

    private fun markGood(context: Context) {
        prefs(context).edit()
            .putLong(KEY_GOOD_WALL, System.currentTimeMillis())
            .putLong(KEY_GOOD_ELAPSED, SystemClock.elapsedRealtime())
            .putInt(KEY_GOOD_BOOT, bootCount(context))
            .apply()
    }

    private fun bootCount(context: Context): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

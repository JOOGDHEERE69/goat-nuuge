package com.xawile.goatnuuge.net

import android.content.Context
import com.xawile.goatnuuge.engine.LogWriter
import com.xawile.goatnuuge.engine.PinVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The Xawile system Supabase project: same accounts, same licences. Only the
 * publishable key is here; never a service-role key.
 */
object Supabase {
    const val URL_BASE = "https://idhyxqdtevyfgiwqnqlp.supabase.co"
    const val PUBLISHABLE_KEY = "sb_publishable_lbuKglHeV1nnV7MABPu__Q_fMVPaMwn"

    class Response(val code: Int, val body: String) {
        val ok get() = code in 200..299
        fun json(): JSONObject = try {
            JSONObject(body)
        } catch (_: Exception) {
            JSONObject()
        }

        /** The server's own words for an error, if any. */
        fun errorText(): String {
            val j = json()
            return listOf("msg", "error_description", "message", "error")
                .firstNotNullOfOrNull { k -> j.optString(k).takeIf { it.isNotBlank() } }
                ?: "Error $code"
        }
    }

    /** @throws IOException when there is no connection. */
    suspend fun call(method: String, path: String, body: JSONObject? = null, bearer: String? = null): Response =
        withContext(Dispatchers.IO) {
            val conn = URL(URL_BASE + path).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000
                conn.setRequestProperty("apikey", PUBLISHABLE_KEY)
                conn.setRequestProperty("Accept", "application/json")
                if (bearer != null) conn.setRequestProperty("Authorization", "Bearer $bearer")
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                Response(code, text)
            } finally {
                conn.disconnect()
            }
        }
}

/** The signed-in account. Tokens are sealed with the Keystore key at rest. */
data class Session(
    val accessToken: String,
    val refreshToken: String,
    /** Epoch seconds. */
    val expiresAt: Long,
    val userId: String,
    val email: String,
) {
    companion object {
        private const val PREFS = "goat_session"
        private const val KEY = "session"

        fun load(context: Context): Session? {
            val sealed = prefs(context).getString(KEY, null) ?: return null
            return try {
                val j = JSONObject(PinVault.open(sealed))
                Session(
                    j.getString("access"), j.getString("refresh"), j.getLong("exp"),
                    j.getString("uid"), j.optString("email"),
                )
            } catch (_: Exception) {
                null
            }
        }

        fun save(context: Context, s: Session) {
            val j = JSONObject()
                .put("access", s.accessToken).put("refresh", s.refreshToken)
                .put("exp", s.expiresAt).put("uid", s.userId).put("email", s.email)
            prefs(context).edit().putString(KEY, PinVault.seal(j.toString())).apply()
        }

        fun clear(context: Context) = prefs(context).edit().clear().apply()

        fun fromAuth(j: JSONObject, fallbackEmail: String): Session {
            val user = j.optJSONObject("user") ?: JSONObject()
            val expiresAt = j.optLong("expires_at").takeIf { it > 0 }
                ?: (System.currentTimeMillis() / 1000 + j.optLong("expires_in", 3600))
            return Session(
                accessToken = j.getString("access_token"),
                refreshToken = j.getString("refresh_token"),
                expiresAt = expiresAt,
                userId = user.getString("id"),
                email = user.optString("email").ifBlank { fallbackEmail },
            )
        }

        private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}

/** Email + password sign-in. There is no sign-up: accounts come from Xawile system. */
object Auth {
    sealed class Result {
        data object Ok : Result()
        data class Failed(val message: String) : Result()
    }

    suspend fun signIn(context: Context, email: String, password: String): Result =
        try {
            val r = Supabase.call(
                "POST", "/auth/v1/token?grant_type=password",
                JSONObject().put("email", email.trim()).put("password", password),
            )
            if (r.ok) {
                Session.save(context, Session.fromAuth(r.json(), email.trim()))
                Result.Ok
            } else {
                val text = r.errorText()
                Result.Failed(
                    if (text.contains("invalid", ignoreCase = true)) "Wrong email or password." else text,
                )
            }
        } catch (_: IOException) {
            Result.Failed("No connection. Check the internet and try again.")
        } catch (e: Exception) {
            Result.Failed("Sign-in failed: ${e.javaClass.simpleName}")
        }

    /**
     * A usable access token, refreshed when it is about to expire.
     * @throws IOException when there is no connection.
     * @return null when the session is gone (sign in again).
     */
    suspend fun accessToken(context: Context, forceRefresh: Boolean = false): String? {
        val s = Session.load(context) ?: return null
        val now = System.currentTimeMillis() / 1000
        if (!forceRefresh && s.expiresAt - now > 60) return s.accessToken
        val r = Supabase.call(
            "POST", "/auth/v1/token?grant_type=refresh_token",
            JSONObject().put("refresh_token", s.refreshToken),
        )
        if (r.ok) {
            val fresh = Session.fromAuth(r.json(), s.email)
            Session.save(context, fresh)
            return fresh.accessToken
        }
        if (r.code in 400..499) {
            LogWriter.warn(context, "auth", "Session refresh refused (${r.code}): signed out")
            Session.clear(context)
            return null
        }
        throw IOException("Refresh failed with ${r.code}")
    }

    /**
     * Signs out this phone only (scope=local), so Xawile stays signed in on
     * the customer's other phone. The local session goes whatever the server says.
     */
    suspend fun signOut(context: Context) {
        val token = Session.load(context)?.accessToken
        if (token != null) {
            try {
                Supabase.call("POST", "/auth/v1/logout?scope=local", bearer = token)
            } catch (_: Exception) {
                // Offline: the local session is cleared anyway.
            }
        }
        Session.clear(context)
        Licence.forget(context)
    }
}

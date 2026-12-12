package com.xawile.goatnuuge.engine

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One recorded buy, kept on the phone only (last [Store.MAX_BUYS]). */
data class Buy(
    val at: Long,
    val exchanger: String,
    val shillings: Long,
    val tix: String,
    val subId: Int,
)

/**
 * Everything the app keeps, in private SharedPreferences. Never holds the
 * PIN ([PinVault]) or plain session tokens ([Session]).
 */
object Store {
    const val PREFS = "goat_store"
    const val DAILY_LIMIT = 20
    const val MAX_BUYS = 100

    private const val KEY_NUMBERS = "numbers"
    private const val KEY_AMOUNT = "amount"
    private const val KEY_SUB_ID = "sub_id"
    private const val KEY_BUYS = "buys"
    private const val KEY_LAST_BALANCE = "last_balance"
    private const val COUNT_PREFIX = "count_"
    private const val TIX_PREFIX = "tix_"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ------------------------------------------------------------ settings

    fun numbers(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_NUMBERS, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveNumbers(context: Context, numbers: List<String>) {
        prefs(context).edit().putString(KEY_NUMBERS, JSONArray(numbers).toString()).apply()
    }

    fun amount(context: Context): Long = prefs(context).getLong(KEY_AMOUNT, 0L)

    fun saveAmount(context: Context, shillings: Long) {
        prefs(context).edit().putLong(KEY_AMOUNT, shillings).apply()
    }

    /** The chosen SIM's subscription ID, or -1 when none is chosen. */
    fun subId(context: Context): Int = prefs(context).getInt(KEY_SUB_ID, -1)

    fun saveSubId(context: Context, subId: Int) {
        prefs(context).edit().putInt(KEY_SUB_ID, subId).apply()
    }

    /** Shillings left as of the last buy (from B), or -1 when not known. */
    fun lastBalance(context: Context): Long = prefs(context).getLong(KEY_LAST_BALANCE, -1L)

    // ------------------------------------------------------------ counting

    /** The phone's local date, e.g. 2026-12-12. */
    fun today(now: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

    /** Successful buys today on [subId]. */
    fun countToday(context: Context, subId: Int): Int =
        prefs(context).getInt("$COUNT_PREFIX${subId}_${today()}", 0)

    /**
     * Records one success. Counted once per Tix ID, per SIM and per day.
     * @return false when this Tix was already counted (a stacked repeat).
     */
    @Synchronized
    fun recordBuy(context: Context, buy: Buy, balance: Long?): Boolean {
        val prefs = prefs(context)
        val day = today(buy.at)
        val tixKey = "$TIX_PREFIX${buy.subId}_$day"
        val seen = JSONArray(prefs.getString(tixKey, "[]") ?: "[]")
        for (i in 0 until seen.length()) if (seen.getString(i) == buy.tix) return false
        seen.put(buy.tix)
        val countKey = "$COUNT_PREFIX${buy.subId}_$day"
        val buys = JSONArray(prefs.getString(KEY_BUYS, "[]") ?: "[]")
        val kept = JSONArray().put(
            JSONObject()
                .put("at", buy.at)
                .put("exchanger", buy.exchanger)
                .put("shillings", buy.shillings)
                .put("tix", buy.tix)
                .put("sub", buy.subId),
        )
        for (i in 0 until minOf(buys.length(), MAX_BUYS - 1)) kept.put(buys.get(i))
        val edit = prefs.edit()
            .putString(tixKey, seen.toString())
            .putInt(countKey, prefs.getInt(countKey, 0) + 1)
            .putString(KEY_BUYS, kept.toString())
        if (balance != null) edit.putLong(KEY_LAST_BALANCE, balance)
        edit.apply()
        pruneOldDays(prefs, day)
        return true
    }

    /** Recent buys, newest first. */
    fun buys(context: Context): List<Buy> {
        val array = try {
            JSONArray(prefs(context).getString(KEY_BUYS, "[]") ?: "[]")
        } catch (_: Exception) {
            return emptyList()
        }
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            Buy(o.optLong("at"), o.optString("exchanger"), o.optLong("shillings"), o.optString("tix"), o.optInt("sub"))
        }
    }

    /** Count and Tix keys of earlier days are dropped (kept: today and yesterday). */
    private fun pruneOldDays(prefs: SharedPreferences, today: String) {
        val yesterday = today(System.currentTimeMillis() - 24 * 60 * 60_000L)
        val stale = prefs.all.keys.filter { key ->
            (key.startsWith(COUNT_PREFIX) || key.startsWith(TIX_PREFIX)) &&
                !key.endsWith("_$today") && !key.endsWith("_$yesterday")
        }
        if (stale.isEmpty()) return
        val edit = prefs.edit()
        stale.forEach { edit.remove(it) }
        edit.apply()
    }
}

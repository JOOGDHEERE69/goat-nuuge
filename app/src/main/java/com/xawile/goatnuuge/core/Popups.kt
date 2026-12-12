package com.xawile.goatnuuge.core

/**
 * What an eDahab USSD pop-up says (the table in CLAUDE.md §2). Plain Kotlin,
 * no Android imports, so every row is covered by JUnit tests.
 */
enum class PopupKind {
    /** A — "Waxaad ka sarrifanaysaa …": asks for the PIN. Type it once, press Send. */
    PIN_PROMPT,

    /** B — "Waxaad Ka sarrifatay …": the buy went through. Count it, press Cancel. */
    SUCCESS,

    /** C — "Hadhaa Kugu Filani Kuuguma Jiro.": no dollars on that number. */
    NO_DOLLARS,

    /** D — "Dirihu wuxuu Gaadhay Xadiga Lacagta …": the daily limit. Stop. */
    DAILY_LIMIT,

    /** E — "Connection problem or invalid MMI code.": dial the same number again. */
    NETWORK,

    /** F — "USSD code running…": wait. */
    RUNNING,

    /** G — anything else: log it, close it, next number. */
    UNKNOWN,
}

/** What a success pop-up (B) tells us. Any part can be missing. */
data class BuyReceipt(
    val tix: String?,
    val shillings: Long?,
    val balance: Long?,
)

object Popups {
    /**
     * Android stacks a new USSD answer into a pop-up that is still open:
     * newest first, each one above a "----------" line.
     */
    private val STACK_SEPARATOR = Regex("\\s*-{6,}\\s*")
    /** Includes non-breaking spaces, which Java's \s does not match. */
    private val WHITESPACE = Regex("[\\s\\u00A0\\u2007\\u202F]+")

    private val RUNNING = Regex("ussd code running|running…|running\\.\\.\\.|please wait")

    private val TIX = Regex("tix\\s*:\\s*([a-z0-9][a-z0-9.]*[a-z0-9])", RegexOption.IGNORE_CASE)
    private val BOUGHT = Regex("sarrifatay\\s+([\\d,]+)\\s*shilling", RegexOption.IGNORE_CASE)
    /** "Hadhagaagu waa 37,820 Shilling" — any spelling of hadhaagaagu. */
    private val BALANCE = Regex("hadh\\w*gu\\s+waa\\s+([\\d,]+)", RegexOption.IGNORE_CASE)

    /** Lower-cased, whitespace collapsed: the form every key is matched on. */
    fun normalize(text: String): String = text.lowercase().replace(WHITESPACE, " ").trim()

    /** The newest answer of a pop-up that may hold several stacked answers. */
    fun latestMessage(text: String): String =
        text.split(STACK_SEPARATOR).firstOrNull { it.isNotBlank() }?.trim() ?: text.trim()

    /**
     * Classifies one pop-up's text. B is checked before A: they differ by
     * one word (sarrifatay = you bought, sarrifanaysaa = you are buying),
     * and typing the PIN into B, or pressing Send on it, must never happen.
     */
    fun classify(text: String): PopupKind {
        val t = normalize(latestMessage(text))
        return when {
            t.isEmpty() -> PopupKind.UNKNOWN
            "ka sarrifatay" in t -> PopupKind.SUCCESS
            "ka sarrifanaysaa" in t -> PopupKind.PIN_PROMPT
            "kuuguma jiro" in t -> PopupKind.NO_DOLLARS
            "xadiga lacagta" in t || "dirihu wuxuu gaadhay" in t -> PopupKind.DAILY_LIMIT
            "connection problem" in t || "invalid mmi" in t -> PopupKind.NETWORK
            t.length < 80 && RUNNING.containsMatchIn(t) -> PopupKind.RUNNING
            else -> PopupKind.UNKNOWN
        }
    }

    /** True for the phone's own "USSD code running…" progress pop-up. */
    fun isRunning(text: String): Boolean = classify(text) == PopupKind.RUNNING

    /** Reads the Tix ID, the shillings bought and the balance left from B. */
    fun receipt(text: String): BuyReceipt {
        val latest = latestMessage(text)
        return BuyReceipt(
            tix = TIX.find(latest)?.groupValues?.get(1)?.uppercase(),
            shillings = BOUGHT.find(latest)?.groupValues?.get(1)?.let(::parseWhole),
            balance = BALANCE.find(latest)?.groupValues?.get(1)?.let(::parseWhole),
        )
    }

    private fun parseWhole(digits: String): Long? = digits.replace(",", "").toLongOrNull()
}

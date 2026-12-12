package com.xawile.goatnuuge.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telecom.TelecomManager
import com.xawile.goatnuuge.MainActivity
import com.xawile.goatnuuge.core.Numbers
import com.xawile.goatnuuge.core.PopupKind
import com.xawile.goatnuuge.core.Popups
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Why the loop stopped. */
enum class StopReason(val message: String, val alert: Boolean) {
    USER("Stopped.", false),
    LIMIT_COUNT("${Store.DAILY_LIMIT} buys today on this SIM.", true),
    LIMIT_EDAHAB("eDahab says the daily limit is reached.", true),
    SHILLINGS_OUT("Shillings ran out.", true),
    LICENCE("No valid licence. Stopped.", true),
    PERMISSION("A permission was taken away. Open Permissions and allow it again.", true),
    ACCESSIBILITY_OFF("The accessibility service was turned off.", true),
    SIM_REMOVED("The chosen SIM was removed.", true),
    NO_PIN("The saved PIN could not be read. Set it again.", true),
    STUCK("A pop-up would not close. Close it and press Start again.", true),
    DIAL_FAILED("The phone refused to dial.", true),
}

/** What the screens and the floating pill show. */
data class LoopStatus(
    val running: Boolean = false,
    val stopping: Boolean = false,
    val paused: Boolean = false,
    val number: String? = null,
    val bought: Boolean = false,
    val tries: Int = 0,
    val today: Int = 0,
    val balance: Long = -1,
    val lastStop: StopReason? = null,
    /** Set when the limit alert must be shown; the UI clears it. */
    val limitAlert: Boolean = false,
)

/**
 * The buy loop (CLAUDE.md §3): one USSD request at a time, round and round
 * the exchanger numbers, as fast as eDahab answers, until a stop condition.
 * Runs on the main thread, driven by a 100 ms poll plus accessibility events.
 *
 * Phases:
 *  - CLEAR: close every USSD pop-up (Cancel if it has an input field, else
 *    OK), wait while "running…" shows, until nothing is left;
 *  - SETTLE: ~300 ms of nothing on screen, then dial (paused while locked);
 *  - WAIT: after the dial, read pop-ups: PIN prompt → PIN + Send (once per
 *    dial), an answer → act on it and go back to CLEAR.
 * Never dials while anything is open: the phone would send the new code
 * into the open prompt as its PIN.
 */
object BuyLoop {
    private enum class Phase { IDLE, CLEAR, SETTLE, WAIT }

    private const val POLL_MS = 100L
    private const val SETTLE_MS = 300L
    private const val ANSWER_TIMEOUT_MS = 30_000L
    private const val RUNNING_TIMEOUT_MS = 60_000L
    private const val REPRESS_MS = 1_000L
    private const val BACK_AFTER_MS = 15_000L
    private const val STUCK_AFTER_MS = 75_000L
    private const val SEND_GRACE_MS = 5_000L
    private const val GUARD_EVERY_MS = 1_000L
    private const val SIM_EVERY_MS = 3_000L

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var app: Context

    private val _status = MutableStateFlow(LoopStatus())
    val status: StateFlow<LoopStatus> = _status.asStateFlow()

    @Volatile
    var isActive = false
        private set

    // Run settings
    private var numbers: List<String> = emptyList()
    private var amount = 0L
    private var subId = -1
    private var index = 0

    // Phase state
    private var phase = Phase.IDLE
    private var phaseSince = 0L
    private var settleAt = 0L
    private var lastBackAt = 0L
    private var pendingStop: StopReason? = null
    private var stopping = false
    private val pressedAt = mutableMapOf<Int, Long>()

    // The current dial
    private var dialSerial = 0
    private var dialAt = 0L
    private var lastActionAt = 0L
    private var pinSent = false
    private var pinSentAt = 0L
    private var promptWindow = -1
    private var promptText = ""
    private var answered = false
    private var answerAt = 0L
    private var seenKey = ""

    private var lastGuardAt = 0L
    private var lastSimAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (!isActive) return
            try {
                step()
            } catch (e: Exception) {
                LogWriter.error(app, "loop", "Step failed: ${e.javaClass.simpleName}: ${e.message}")
            }
            if (isActive) {
                handler.removeCallbacks(this)
                handler.postDelayed(this, POLL_MS)
            }
        }
    }

    private fun now() = SystemClock.elapsedRealtime()

    // ------------------------------------------------------------ control

    fun init(context: Context) {
        app = context.applicationContext
        val sub = Store.subId(app)
        _status.update { it.copy(today = if (sub >= 0) Store.countToday(app, sub) else 0, balance = Store.lastBalance(app)) }
    }

    /** Re-reads today's count (after a SIM change or at midnight). */
    fun refreshCount(context: Context) {
        if (isActive) return
        val sub = Store.subId(context)
        _status.update { it.copy(today = if (sub >= 0) Store.countToday(context, sub) else 0, balance = Store.lastBalance(context)) }
    }

    /** Called by [RunService] once it is in the foreground. Checks were done by the UI. */
    fun start(context: Context, numbers: List<String>, amount: Long, subId: Int) {
        if (isActive) return
        app = context.applicationContext
        this.numbers = numbers
        this.amount = amount
        this.subId = subId
        index = 0
        pendingStop = null
        stopping = false
        pressedAt.clear()
        isActive = true
        val today = Store.countToday(app, subId)
        _status.value = LoopStatus(
            running = true, number = numbers.first(), today = today,
            balance = Store.lastBalance(app),
        )
        LogWriter.info(
            app, "loop",
            "Start: ${numbers.size} number(s), ${Numbers.formatThousands(amount)} shillings, SIM sub $subId, $today/${Store.DAILY_LIMIT} today",
        )
        UssdService.instance?.showPill(today)
        enter(Phase.CLEAR)
        handler.post(tick)
    }

    /** Stop from the app, the notification or the floating pill. Takes effect at once. */
    fun userStop(context: Context, from: String) {
        if (!isActive) return
        if (!::app.isInitialized) app = context.applicationContext
        LogWriter.info(app, "loop", "Stop pressed ($from)")
        if (phase == Phase.WAIT && pinSent && !answered) {
            // The PIN went out: read the answer (a buy may have gone through), close it, dial nothing more.
            stopping = true
            pendingStop = StopReason.USER
            _status.update { it.copy(stopping = true) }
            return
        }
        // Cancel whatever is open, then stop.
        UssdService.instance?.let { svc ->
            for (p in svc.popups()) {
                if (p.running) continue
                if (Popups.classify(p.text) == PopupKind.SUCCESS) recordSuccess(p.text, stray = true)
                svc.close(p)
            }
        }
        finish(StopReason.USER)
    }

    /** Wakes the loop at once (an accessibility event). */
    fun poke() {
        if (!isActive) return
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    fun onAccessibilityLost() {
        if (isActive) handler.post { finish(StopReason.ACCESSIBILITY_OFF) }
    }

    /** From [RunService]'s licence check. */
    fun licenceLost() {
        if (isActive) handler.post { finish(StopReason.LICENCE) }
    }

    fun clearLimitAlert() = _status.update { it.copy(limitAlert = false) }

    // --------------------------------------------------------------- loop

    private fun enter(next: Phase) {
        phase = next
        phaseSince = now()
        if (next == Phase.CLEAR) lastBackAt = 0L
    }

    private fun step() {
        val svc = UssdService.instance ?: return finish(StopReason.ACCESSIBILITY_OFF)
        if (!guardsOk()) return
        when (phase) {
            Phase.IDLE -> Unit
            Phase.CLEAR -> clear(svc)
            Phase.SETTLE -> settle(svc)
            Phase.WAIT -> await(svc)
        }
    }

    /** Permissions, the accessibility service and the SIM, checked while running. */
    private fun guardsOk(): Boolean {
        val t = now()
        if (t - lastGuardAt < GUARD_EVERY_MS) return true
        lastGuardAt = t
        if (!Guards.hasCall(app) || !Guards.hasPhoneState(app)) {
            finish(StopReason.PERMISSION)
            return false
        }
        if (!Guards.hasAccessibility(app)) {
            finish(StopReason.ACCESSIBILITY_OFF)
            return false
        }
        if (t - lastSimAt >= SIM_EVERY_MS) {
            lastSimAt = t
            if (!Sims.isPresent(app, subId)) {
                finish(StopReason.SIM_REMOVED)
                return false
            }
        }
        return true
    }

    /** Closes everything on screen; once nothing is left, settles, then dials. */
    private fun clear(svc: UssdService) {
        val t = now()
        val open = svc.popups()
        if (open.isEmpty()) {
            if (answered && answerAt > 0) {
                LogWriter.info(app, "loop", "Closed (+${t - dialAt} ms)")
                answerAt = 0
            }
            pendingStop?.let { return finish(it) }
            settleAt = t + SETTLE_MS
            enter(Phase.SETTLE)
            return
        }
        for (p in open) {
            if (p.running) continue
            val last = pressedAt[p.windowId]
            if (last != null && t - last < REPRESS_MS) continue
            // A late or stacked answer still counts.
            when (Popups.classify(p.text)) {
                PopupKind.SUCCESS -> recordSuccess(p.text, stray = true)
                PopupKind.DAILY_LIMIT -> if (pendingStop == null) pendingStop = StopReason.LIMIT_EDAHAB
                else -> Unit
            }
            svc.close(p)
            pressedAt[p.windowId] = t
        }
        val waited = t - phaseSince
        val stuck = open.any { !it.running } || waited > RUNNING_TIMEOUT_MS
        if (waited > BACK_AFTER_MS && t - lastBackAt > 10_000L && stuck) {
            LogWriter.warn(app, "loop", "A pop-up is still open after ${waited / 1000} s, pressing Back")
            svc.pressBack()
            lastBackAt = t
        }
        if (waited > STUCK_AFTER_MS) {
            LogWriter.error(app, "loop", "Line not clear after ${waited / 1000} s: ${scrub(open.first().text)}")
            finish(pendingStop ?: StopReason.STUCK)
        }
    }

    private fun settle(svc: UssdService) {
        if (svc.popups().isNotEmpty()) {
            enter(Phase.CLEAR)
            return
        }
        pendingStop?.let { return finish(it) }
        if (now() < settleAt) return
        if (Guards.isLocked(app)) {
            if (!_status.value.paused) {
                LogWriter.info(app, "loop", "Phone locked: paused")
                _status.update { it.copy(paused = true) }
            }
            return
        }
        if (_status.value.paused) {
            LogWriter.info(app, "loop", "Unlocked: going on")
            _status.update { it.copy(paused = false) }
        }
        dial()
    }

    private fun dial() {
        val number = numbers[index]
        val code = Numbers.exchangeCode(number, amount)
        dialSerial++
        pinSent = false
        answered = false
        promptWindow = -1
        promptText = ""
        seenKey = ""
        pressedAt.clear()
        dialAt = now()
        lastActionAt = dialAt
        val tries = _status.value.tries + 1
        _status.update { it.copy(tries = tries, number = number, bought = false) }
        try {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(code)}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            Sims.phoneAccount(app, subId)?.let { intent.putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it) }
            app.startActivity(intent)
        } catch (e: Exception) {
            LogWriter.error(app, "loop", "Dial failed: ${e.javaClass.simpleName}: ${e.message}")
            finish(StopReason.DIAL_FAILED)
            return
        }
        LogWriter.info(app, "loop", "Dial #$tries → $number, ${Numbers.formatThousands(amount)} shillings")
        enter(Phase.WAIT)
    }

    /** After the dial: answers the PIN prompt once, then acts on eDahab's answer. */
    private fun await(svc: UssdService) {
        val t = now()
        val open = svc.popups()
        val popup = open.firstOrNull { !it.running }
        if (popup == null) {
            val limit = if (open.any { it.running }) RUNNING_TIMEOUT_MS else ANSWER_TIMEOUT_MS
            if (t - lastActionAt > limit) {
                LogWriter.warn(app, "loop", "No answer ${limit / 1000} s after the last step, going on")
                afterAnswer(advance = true)
            }
            return
        }
        val kind = Popups.classify(popup.text)
        val key = "${popup.windowId}:${popup.text.hashCode()}"
        if (key != seenKey) {
            seenKey = key
            val label = if (kind == PopupKind.PIN_PROMPT) "Prompt seen" else "Answer: ${kind.name}"
            LogWriter.info(app, "loop", "$label (+${t - dialAt} ms)")
        }
        when (kind) {
            PopupKind.SUCCESS -> {
                recordSuccess(popup.text, stray = false)
                closeAnswer(svc, popup)
                afterAnswer(advance = false) // the same number may have more dollars
            }
            PopupKind.PIN_PROMPT -> handlePrompt(svc, popup, t)
            PopupKind.NO_DOLLARS -> {
                closeAnswer(svc, popup)
                afterAnswer(advance = true)
            }
            PopupKind.DAILY_LIMIT -> {
                closeAnswer(svc, popup)
                if (pendingStop == null || pendingStop == StopReason.USER) pendingStop = StopReason.LIMIT_EDAHAB
                afterAnswer(advance = false)
            }
            PopupKind.NETWORK -> {
                closeAnswer(svc, popup)
                afterAnswer(advance = false) // dial the same number again
            }
            PopupKind.UNKNOWN, PopupKind.RUNNING -> {
                LogWriter.warn(app, "loop", "Unknown pop-up: ${scrub(popup.text)}")
                closeAnswer(svc, popup)
                afterAnswer(advance = true)
            }
        }
    }

    private fun handlePrompt(svc: UssdService, popup: UssdPopup, t: Long) {
        if (stopping) {
            svc.close(popup)
            afterAnswer(advance = false)
            return
        }
        if (pinSent) {
            // Send was pressed: the same prompt can linger a moment. Anything later is not ours to type into.
            if (popup.windowId == promptWindow && popup.text == promptText && t - pinSentAt < SEND_GRACE_MS) return
            LogWriter.warn(app, "loop", "PIN prompt again after the PIN was sent: cancelled")
            closeAnswer(svc, popup)
            afterAnswer(advance = true)
            return
        }
        if (!popup.hasInput) {
            // The input field hasn't rendered yet.
            if (t - lastActionAt > ANSWER_TIMEOUT_MS) {
                closeAnswer(svc, popup)
                afterAnswer(advance = true)
            }
            return
        }
        val pin = PinVault.readPin(app)
        if (pin.isEmpty()) {
            svc.close(popup)
            pendingStop = StopReason.NO_PIN
            afterAnswer(advance = false)
            return
        }
        // Type at most once per dial, whatever happens next.
        pinSent = true
        pinSentAt = t
        lastActionAt = t
        promptWindow = popup.windowId
        promptText = popup.text
        if (svc.typePin(popup, pin) && svc.pressSend(popup)) {
            LogWriter.info(app, "loop", "PIN sent (+${now() - dialAt} ms)")
        } else {
            LogWriter.warn(app, "loop", "Could not type the PIN or press Send: cancelled")
            svc.close(popup)
            afterAnswer(advance = true)
        }
    }

    private fun closeAnswer(svc: UssdService, popup: UssdPopup) {
        svc.close(popup)
        pressedAt[popup.windowId] = now()
    }

    private fun afterAnswer(advance: Boolean) {
        answered = true
        answerAt = now()
        lastActionAt = answerAt
        if (advance && numbers.isNotEmpty()) index = (index + 1) % numbers.size
        if (stopping && pendingStop == null) pendingStop = StopReason.USER
        _status.update { it.copy(number = numbers.getOrNull(index)) }
        enter(Phase.CLEAR)
    }

    /**
     * Counts a success once per Tix ID. A stray (late or stacked) success is
     * only counted when it carries a Tix, so a pop-up seen twice never counts twice.
     */
    private fun recordSuccess(text: String, stray: Boolean) {
        val receipt = Popups.receipt(text)
        if (stray && receipt.tix == null) return
        val tix = receipt.tix ?: "DIAL-${System.currentTimeMillis()}-$dialSerial"
        val number = numbers.getOrNull(index) ?: ""
        val buy = Buy(System.currentTimeMillis(), number, receipt.shillings ?: amount, tix, subId)
        val counted = Store.recordBuy(app, buy, receipt.balance)
        if (!counted) return
        val today = Store.countToday(app, subId)
        LogWriter.info(
            app, "loop",
            "Bought ${Numbers.formatThousands(buy.shillings)} shillings from $number, Tix $tix, " +
                "balance ${receipt.balance?.let { Numbers.formatThousands(it) } ?: "?"} — $today/${Store.DAILY_LIMIT} today",
        )
        _status.update {
            it.copy(today = today, bought = true, balance = receipt.balance ?: it.balance)
        }
        UssdService.instance?.updatePill(today)
        if (pendingStop == null || pendingStop == StopReason.USER) {
            when {
                today >= Store.DAILY_LIMIT -> pendingStop = StopReason.LIMIT_COUNT
                receipt.balance != null && receipt.balance < amount -> pendingStop = StopReason.SHILLINGS_OUT
            }
        }
    }

    private fun scrub(text: String) = PinVault.scrub(app, text).take(300)

    private fun finish(reason: StopReason) {
        if (!isActive) return
        isActive = false
        phase = Phase.IDLE
        handler.removeCallbacks(tick)
        UssdService.instance?.hidePill()
        val limit = reason == StopReason.LIMIT_COUNT || reason == StopReason.LIMIT_EDAHAB
        _status.update {
            it.copy(running = false, stopping = false, paused = false, lastStop = reason, limitAlert = limit)
        }
        LogWriter.info(app, "loop", "Stopped: ${reason.name} after ${_status.value.tries} tries, ${_status.value.today}/${Store.DAILY_LIMIT} today")
        when (reason) {
            StopReason.USER -> Unit
            StopReason.LIMIT_COUNT, StopReason.LIMIT_EDAHAB -> Alerts.limit(app)
            StopReason.SHILLINGS_OUT -> Alerts.shillingsOut(app, _status.value.balance.coerceAtLeast(0), amount)
            else -> Alerts.stopped(app, reason.message)
        }
        if (reason.alert) bringAppToFront()
        RunService.stop(app)
    }

    private fun bringAppToFront() {
        try {
            app.startActivity(
                Intent(app, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
            )
        } catch (_: Exception) {
            // The notification still tells the customer.
        }
    }
}

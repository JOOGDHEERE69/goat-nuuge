package com.xawile.goatnuuge.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xawile.goatnuuge.core.Numbers
import com.xawile.goatnuuge.engine.Buy
import com.xawile.goatnuuge.engine.BuyLoop
import com.xawile.goatnuuge.engine.Guards
import com.xawile.goatnuuge.engine.LogWriter
import com.xawile.goatnuuge.engine.Need
import com.xawile.goatnuuge.engine.PinVault
import com.xawile.goatnuuge.engine.RunService
import com.xawile.goatnuuge.engine.Sim
import com.xawile.goatnuuge.engine.Sims
import com.xawile.goatnuuge.engine.StopReason
import com.xawile.goatnuuge.engine.Store
import com.xawile.goatnuuge.net.Auth
import com.xawile.goatnuuge.net.Licence
import com.xawile.goatnuuge.net.Session
import kotlinx.coroutines.launch

enum class Screen { LOADING, SIGN_IN, HOME, PERMISSIONS, LOG }

data class Notice(val title: String, val text: String)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()

    var screen by mutableStateOf(Screen.LOADING)
        private set
    var email by mutableStateOf("")
        private set
    var numbers by mutableStateOf(emptyList<String>())
        private set
    var amountText by mutableStateOf("")
        private set
    var subId by mutableStateOf(-1)
        private set
    var sims by mutableStateOf(emptyList<Sim>())
        private set
    /** Buys today per SIM: the limit is per buyer number. */
    var simCounts by mutableStateOf(emptyMap<Int, Int>())
        private set
    var hasPin by mutableStateOf(false)
        private set
    var missing by mutableStateOf(emptyList<Need>())
        private set
    var buys by mutableStateOf(emptyList<Buy>())
        private set
    var licence by mutableStateOf<Licence.Result?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<Notice?>(null)
    var askXawile by mutableStateOf(false)
    var showLimit by mutableStateOf(false)

    val loop = BuyLoop.status

    init {
        BuyLoop.init(ctx)
        reload()
        val session = Session.load(ctx)
        if (session == null) {
            screen = Screen.SIGN_IN
        } else {
            email = session.email
            screen = Screen.HOME
            checkLicence()
        }
        viewModelScope.launch {
            var wasRunning = BuyLoop.status.value.running
            BuyLoop.status.collect { s ->
                buys = Store.buys(ctx)
                simCounts = sims.associate { it.subId to Store.countToday(ctx, it.subId) }
                if (s.limitAlert) showLimit = true
                if (wasRunning && !s.running) {
                    val reason = s.lastStop
                    if (reason != null && reason.alert && reason != StopReason.LIMIT_COUNT && reason != StopReason.LIMIT_EDAHAB) {
                        notice = Notice("Stopped", reason.message)
                    }
                    if (reason == StopReason.LICENCE) checkLicence()
                }
                wasRunning = s.running
            }
        }
    }

    /** Settings, SIMs, permissions and today's count, re-read on every resume. */
    fun reload() {
        numbers = Store.numbers(ctx)
        val amount = Store.amount(ctx)
        amountText = if (amount > 0) amount.toString() else ""
        hasPin = PinVault.hasPin(ctx)
        missing = Guards.missing(ctx)
        sims = Sims.active(ctx)
        var sub = Store.subId(ctx)
        if (sims.size == 1 && sub != sims[0].subId && !BuyLoop.isActive) {
            sub = sims[0].subId
            Store.saveSubId(ctx, sub)
        }
        subId = sub
        simCounts = sims.associate { it.subId to Store.countToday(ctx, it.subId) }
        BuyLoop.refreshCount(ctx)
        buys = Store.buys(ctx)
    }

    /** The chosen SIM's label, or null when none is chosen or it is gone. */
    val simLabel: String? get() = sims.firstOrNull { it.subId == subId }?.label

    fun go(to: Screen) {
        if (to == Screen.HOME) reload()
        screen = to
    }

    // ------------------------------------------------------------ account

    fun signIn(emailInput: String, password: String) {
        if (busy) return
        if (emailInput.isBlank() || password.isEmpty()) {
            signInError = "Enter your email and password."
            return
        }
        busy = true
        signInError = null
        viewModelScope.launch {
            when (val r = Auth.signIn(ctx, emailInput, password)) {
                is Auth.Result.Ok -> {
                    email = Session.load(ctx)?.email ?: emailInput.trim()
                    LogWriter.info(ctx, "auth", "Signed in")
                    val l = Licence.check(ctx)
                    licence = l
                    busy = false
                    if (l.otherDevice) {
                        // One account, one phone: this phone was refused and signed out.
                        signInError = l.message
                        return@launch
                    }
                    go(if (Guards.missing(ctx).isNotEmpty()) Screen.PERMISSIONS else Screen.HOME)
                }
                is Auth.Result.Failed -> {
                    signInError = r.message
                    busy = false
                }
            }
        }
    }

    fun signOut() {
        if (BuyLoop.isActive) BuyLoop.userStop(ctx, "sign out")
        viewModelScope.launch {
            Auth.signOut(ctx)
            LogWriter.info(ctx, "auth", "Signed out on this phone")
            licence = null
            screen = Screen.SIGN_IN
        }
    }

    fun checkLicence() {
        viewModelScope.launch {
            val r = Licence.check(ctx)
            licence = r
            if (r.otherDevice) signInError = r.message
            if (r.signedOut) screen = Screen.SIGN_IN
        }
    }

    // ----------------------------------------------------------- settings

    /** @return an error to show, or null when saved. */
    fun saveNumber(position: Int?, input: String): String? {
        val n = Numbers.normalizeExchanger(input) ?: return "Enter a 9-digit number, e.g. 0657 250 000."
        val list = numbers.toMutableList()
        if (list.withIndex().any { (i, v) -> v == n && i != position }) return "This number is already in the list."
        if (position == null) list += n else list[position] = n
        numbers = list
        Store.saveNumbers(ctx, list)
        return null
    }

    fun deleteNumber(position: Int) {
        val list = numbers.toMutableList().apply { removeAt(position) }
        numbers = list
        Store.saveNumbers(ctx, list)
    }

    fun moveNumber(position: Int, by: Int) {
        val to = position + by
        if (to !in numbers.indices) return
        val list = numbers.toMutableList()
        list.add(to, list.removeAt(position))
        numbers = list
        Store.saveNumbers(ctx, list)
    }

    fun setAmount(input: String) {
        val digits = input.filter { it.isDigit() }.take(12).trimStart('0')
        amountText = digits
        Store.saveAmount(ctx, digits.toLongOrNull() ?: 0L)
    }

    fun chooseSim(sub: Int) {
        subId = sub
        Store.saveSubId(ctx, sub)
        BuyLoop.refreshCount(ctx)
    }

    /** @return an error to show, or null when saved. */
    fun savePin(pin: String, again: String): String? {
        if (!pin.all { it.isDigit() } || pin.length !in 4..8) return "The PIN is 4 to 8 digits."
        if (pin != again) return "The two PINs are not the same."
        PinVault.savePin(ctx, pin)
        hasPin = PinVault.hasPin(ctx)
        LogWriter.info(ctx, "security", "PIN saved")
        return null
    }

    // --------------------------------------------------------- start/stop

    fun start() {
        if (busy || BuyLoop.isActive) return
        missing = Guards.missing(ctx)
        if (missing.isNotEmpty()) {
            screen = Screen.PERMISSIONS
            return
        }
        sims = Sims.active(ctx)
        val sub = subId
        val problem = when {
            sims.isEmpty() -> "No SIM found. Put in your Somtel SIM."
            sims.none { it.subId == sub } -> "Choose the SIM to buy with."
            !PinVault.hasPin(ctx) -> "Set your eDahab PIN first."
            (Numbers.parseAmount(amountText) ?: 0L) <= 0L -> "Enter the shillings per buy."
            numbers.isEmpty() -> "Add at least one exchanger number."
            else -> null
        }
        if (problem != null) {
            notice = Notice("Can't start yet", problem)
            return
        }
        if (Store.countToday(ctx, sub) >= Store.DAILY_LIMIT) {
            showLimit = true
            return
        }
        busy = true
        viewModelScope.launch {
            val l = Licence.check(ctx)
            licence = l
            busy = false
            when {
                l.signedOut -> {
                    if (l.otherDevice) signInError = l.message
                    screen = Screen.SIGN_IN
                }
                !l.allowed -> notice = Notice("No valid licence", l.message)
                Guards.xawileWatching(ctx) -> askXawile = true
                else -> launch()
            }
        }
    }

    /** After the Xawile note: start anyway. */
    fun startAnyway() {
        askXawile = false
        launch()
    }

    private fun launch() {
        val amount = Numbers.parseAmount(amountText) ?: return
        RunService.start(ctx, numbers, amount, subId)
    }

    fun stop() = BuyLoop.userStop(ctx, "app")

    fun dismissLimit() {
        showLimit = false
        BuyLoop.clearLimitAlert()
    }
}

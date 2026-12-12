package com.xawile.goatnuuge.engine

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.xawile.goatnuuge.core.Popups

/** A USSD pop-up on screen, from a known telephony package. */
class UssdPopup(
    val windowId: Int,
    val root: AccessibilityNodeInfo,
    /** Everything the pop-up says, input field excluded. Not scrubbed: keep it in memory only. */
    val text: String,
    val hasInput: Boolean,
    /** The phone's own "USSD code running…" progress pop-up. */
    val running: Boolean,
)

/**
 * Reads and answers the eDahab pop-ups for [BuyLoop]. Does nothing at all
 * while the loop isn't running. Window finding, typing and button presses
 * are taken from Xawile's proven accessibility service:
 *  - all windows are searched, topmost first: on Samsung the pop-up doesn't
 *    take focus while the Phone app is open;
 *  - only known telephony packages are trusted, never the dialer;
 *  - the input field is never read back (it holds the PIN);
 *  - the PIN is typed once and the field checked before Send.
 * Unlike Xawile, a pop-up with an input field is closed with Cancel.
 */
class UssdService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: UssdService? = null
            private set

        /** Packages that host USSD pop-ups across phone makers. Dialer apps are deliberately absent. */
        private val KNOWN_USSD_PACKAGES = setOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.samsung.android.app.telephonyui",
            "com.samsung.android.phone",
            "android",
        )

        private val SEND_TEXTS = listOf("send", "reply", "ok", "submit")
        private val CANCEL_TEXTS = listOf("cancel", "close", "dismiss")
        private val OK_TEXTS = listOf("ok", "close", "dismiss", "done")

        /** Two of these = a call log or dialpad, never a USSD pop-up. */
        private val CALL_LOG_MARKERS = listOf(
            "Filter calls", "Search More", "Declined call",
            "Missed call", "Incoming call", "Outgoing call",
            "Favourites", "Recent", "Call history",
            "No recent calls", "Voicemail",
            "A,B,C", "D,E,F", "G,H,I", "J,K,L", "M,N,O",
            "P,Q,R,S", "T,U,V", "W,X,Y,Z",
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pill: View? = null
    private var pillCount: TextView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        LogWriter.info(this, "a11y", "Accessibility service connected")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        if (instance !== this) return
        instance = null
        hidePill()
        BuyLoop.onAccessibilityLost()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !BuyLoop.isActive) return
        BuyLoop.poke()
    }

    // ------------------------------------------------------------ finding

    /** Every USSD pop-up on screen, topmost first. */
    fun popups(): List<UssdPopup> {
        val roots = try {
            windows.sortedByDescending { it.layer }.mapNotNull { it.root }
        } catch (_: Exception) {
            emptyList()
        }.ifEmpty { listOfNotNull(rootInActiveWindow) }

        val out = mutableListOf<UssdPopup>()
        val seen = mutableSetOf<Int>()
        for (root in roots) {
            val pkg = root.packageName?.toString() ?: continue
            if (pkg == packageName || pkg !in KNOWN_USSD_PACKAGES) continue
            if (!seen.add(root.windowId)) continue
            val text = extractAllText(root)
            if (text.isEmpty() || isCallLog(text)) continue
            // The system package hosts other dialogs too; a USSD answer is short.
            if (pkg == "android" && text.length > 600) continue
            val hasInput = findEditText(root) != null
            val running = !hasInput && Popups.isRunning(text)
            if (!running && !isDialog(root, hasInput)) continue
            out += UssdPopup(root.windowId, root, text, hasInput, running)
        }
        return out
    }

    /** A real pop-up shows a message and a control (a button or an input field). */
    private fun isDialog(root: AccessibilityNodeInfo, hasInput: Boolean): Boolean {
        val hasText = collect(root) { it.className?.toString() == "android.widget.TextView" }.isNotEmpty()
        val hasButton = hasInput || collect(root) { it.className?.toString() == "android.widget.Button" }.isNotEmpty()
        return hasText && hasButton
    }

    private fun isCallLog(text: String): Boolean =
        CALL_LOG_MARKERS.count { text.contains(it, ignoreCase = true) } >= 2

    // ------------------------------------------------------------ actions

    /**
     * Types [pin] into the prompt's field, once, and checks the field holds
     * exactly that many characters before Send may be pressed.
     */
    fun typePin(popup: UssdPopup, pin: String): Boolean {
        val field = findEditText(popup.root) ?: return false
        if (!setText(field, pin)) {
            if (fieldLength(field) != pin.length) {
                // Some fields say "failed" yet took the text: empty it first, never paste on top.
                setText(field, "")
                if ((fieldLength(field) ?: 0) > 0) return false
                if (!paste(field, pin)) return false
            }
        }
        val length = fieldLength(field) ?: return true // a hidden field can't be read: trust the typing
        if (length == pin.length) return true
        LogWriter.warn(this, "a11y", if (length == 0) "PIN field empty after typing, typing again" else "PIN field held something else, typing again")
        setText(field, pin)
        return fieldLength(field)?.let { it == pin.length } ?: true
    }

    /** Presses Send on a PIN prompt. Never called on a success pop-up. */
    fun pressSend(popup: UssdPopup): Boolean {
        if (clickExact(popup.root, SEND_TEXTS)) return true
        // Two buttons: the one that isn't Cancel.
        val buttons = collect(popup.root) { it.className?.toString() == "android.widget.Button" && it.isEnabled }
        val notCancel = buttons.filter { b -> CANCEL_TEXTS.none { b.text?.toString()?.trim().equals(it, ignoreCase = true) } }
        return notCancel.size == 1 && tryClick(notCancel[0])
    }

    /**
     * Closes a pop-up: Cancel when it has an input field (never Send, never
     * OK), else OK. Falls back to the Back key.
     */
    fun close(popup: UssdPopup): Boolean {
        if (popup.running) return false
        val pressed = if (popup.hasInput) {
            clickExact(popup.root, CANCEL_TEXTS)
        } else {
            clickExact(popup.root, OK_TEXTS) || clickOnlyButton(popup.root)
        }
        return pressed || performGlobalAction(GLOBAL_ACTION_BACK)
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    private fun clickExact(root: AccessibilityNodeInfo, labels: List<String>): Boolean {
        for (label in labels) {
            for (node in root.findAccessibilityNodeInfosByText(label)) {
                if (node.isEditable) continue
                val text = node.text?.toString()?.trim() ?: continue
                if (text.equals(label, ignoreCase = true) && tryClick(node)) return true
            }
        }
        return false
    }

    private fun clickOnlyButton(root: AccessibilityNodeInfo): Boolean {
        val buttons = collect(root) { it.className?.toString() == "android.widget.Button" && it.isEnabled }
        return buttons.size == 1 && tryClick(buttons[0])
    }

    private fun tryClick(node: AccessibilityNodeInfo): Boolean {
        if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        var parent = node.parent
        while (parent != null) {
            if (parent.isClickable && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
            parent = parent.parent
        }
        return false
    }

    private fun setText(field: AccessibilityNodeInfo, text: String): Boolean =
        field.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) },
        )

    /** How many characters the field holds — never what they are — or null when unreadable. */
    private fun fieldLength(field: AccessibilityNodeInfo): Int? {
        if (!field.refresh()) return null
        if (field.isShowingHintText) return 0
        val text = field.text ?: return if (field.isPassword) null else 0
        return text.length
    }

    private fun paste(field: AccessibilityNodeInfo, text: String): Boolean =
        try {
            val cm = getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("goatnuuge", text))
            val pasted = field.performAction(AccessibilityNodeInfo.ACTION_FOCUS) &&
                field.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            // The PIN must not linger on the clipboard.
            handler.postDelayed({
                runCatching {
                    if (Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip() else cm.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }, 500)
            pasted
        } catch (_: Exception) {
            false
        }

    private fun findEditText(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        if (root.isEditable) return root
        for (i in 0 until root.childCount) {
            findEditText(root.getChild(i))?.let { return it }
        }
        return null
    }

    private fun collect(root: AccessibilityNodeInfo, match: (AccessibilityNodeInfo) -> Boolean): List<AccessibilityNodeInfo> {
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null) return
            if (match(node)) out += node
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(root)
        return out
    }

    /** All text of a pop-up, input fields skipped (they hold the PIN). */
    private fun extractAllText(root: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null) return
            if (node.isEditable || node.className?.toString()?.startsWith("android.widget.EditText") == true) return
            node.text?.let { sb.append(it).append(' ') }
            node.contentDescription?.let { sb.append(it).append(' ') }
            for (i in 0 until node.childCount) walk(node.getChild(i))
        }
        walk(root)
        return sb.toString().trim()
    }

    // ------------------------------------------------------- floating pill

    /**
     * A small pill at the top with "n / 20" and Stop, above the eDahab
     * pop-ups (which sit in the middle). An accessibility overlay needs no
     * extra permission; it also keeps the screen on while the loop runs.
     */
    @SuppressLint("InternalInsetResource", "DiscouragedApi", "SetTextI18n")
    fun showPill(count: Int) {
        if (pill != null) {
            updatePill(count)
            return
        }
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt() }
        val green = Color.rgb(0x15, 0x80, 0x3D)
        val label = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(14f), 0, dp(10f), 0)
            text = "$count / ${Store.DAILY_LIMIT}"
        }
        val stop = TextView(this).apply {
            text = "Stop"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(16f), dp(8f), dp(16f), dp(8f))
            background = GradientDrawable().apply {
                cornerRadius = dp(14f).toFloat()
                setColor(Color.rgb(0xDC, 0x26, 0x26))
            }
            setOnClickListener { BuyLoop.userStop(this@UssdService, "pill") }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
            background = GradientDrawable().apply {
                cornerRadius = dp(20f).toFloat()
                setColor(green)
            }
            elevation = dp(6f).toFloat()
            keepScreenOn = true
            addView(label)
            addView(stop)
        }
        val statusBar = resources.getIdentifier("status_bar_height", "dimen", "android")
            .takeIf { it > 0 }?.let { resources.getDimensionPixelSize(it) } ?: dp(24f)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = statusBar + dp(8f)
        }
        try {
            getSystemService(WindowManager::class.java).addView(row, params)
            pill = row
            pillCount = label
        } catch (e: Exception) {
            LogWriter.warn(this, "a11y", "Floating Stop could not be shown: ${e.javaClass.simpleName}")
        }
    }

    @SuppressLint("SetTextI18n")
    fun updatePill(count: Int) {
        pillCount?.text = "$count / ${Store.DAILY_LIMIT}"
    }

    fun hidePill() {
        val view = pill ?: return
        pill = null
        pillCount = null
        runCatching { getSystemService(WindowManager::class.java).removeView(view) }
    }
}

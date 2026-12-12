package com.xawile.goatnuuge.engine

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import com.xawile.goatnuuge.net.Licence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while [BuyLoop] runs: a foreground service
 * (specialUse on Android 14+) with a Stop action, a partial wake lock, and
 * the licence check every 30 minutes.
 */
class RunService : Service() {
    companion object {
        const val ACTION_START = "com.xawile.goatnuuge.START"
        const val ACTION_STOP = "com.xawile.goatnuuge.STOP"
        private const val EXTRA_NUMBERS = "numbers"
        private const val EXTRA_AMOUNT = "amount"
        private const val EXTRA_SUB = "sub"
        private const val LICENCE_EVERY_MS = 30 * 60_000L
        private const val WAKE_MS = 60 * 60_000L

        fun start(context: Context, numbers: List<String>, amount: Long, subId: Int) {
            val intent = Intent(context, RunService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_NUMBERS, numbers.toTypedArray())
                .putExtra(EXTRA_AMOUNT, amount)
                .putExtra(EXTRA_SUB, subId)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, RunService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null

    private val licenceCheck = object : Runnable {
        override fun run() {
            wakeLock?.acquire(WAKE_MS) // renewed while running
            scope.launch {
                val result = Licence.check(this@RunService)
                if (!result.allowed) {
                    LogWriter.warn(this@RunService, "licence", "Licence check while running: ${result.message}")
                    BuyLoop.licenceLost()
                }
            }
            handler.postDelayed(this, LICENCE_EVERY_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService() needs startForeground() on every start.
        goForeground("Starting…")
        when (intent?.action) {
            ACTION_STOP -> {
                BuyLoop.userStop(this, "notification")
                if (!BuyLoop.isActive) stopSelf()
            }
            ACTION_START -> {
                val numbers = intent.getStringArrayExtra(EXTRA_NUMBERS)?.toList().orEmpty()
                val amount = intent.getLongExtra(EXTRA_AMOUNT, 0L)
                val sub = intent.getIntExtra(EXTRA_SUB, -1)
                if (numbers.isEmpty() || amount <= 0 || sub < 0) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                acquireWakeLock()
                BuyLoop.start(this, numbers, amount, sub)
                handler.removeCallbacks(licenceCheck)
                handler.postDelayed(licenceCheck, LICENCE_EVERY_MS)
                scope.launch {
                    BuyLoop.status.collectLatest { s ->
                        if (!s.running) return@collectLatest
                        val text = when {
                            s.stopping -> "Stopping: waiting for the last answer"
                            s.paused -> "Paused: unlock the phone"
                            else -> "${s.today} / ${Store.DAILY_LIMIT} today · trying ${s.number ?: ""} · ${s.tries} tries"
                        }
                        getSystemService(NotificationManager::class.java)
                            .notify(Alerts.ID_RUNNING, Alerts.running(this@RunService, text))
                    }
                }
            }
            else -> if (!BuyLoop.isActive) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun goForeground(text: String) {
        val notification = Alerts.running(this, text)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Alerts.ID_RUNNING, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Alerts.ID_RUNNING, notification)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "goatnuuge:loop")
            .apply {
                setReferenceCounted(false)
                acquire(WAKE_MS)
            }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        // Killed from outside (e.g. the system): no dial may go on without the service.
        if (BuyLoop.isActive) BuyLoop.userStop(this, "service ended")
        super.onDestroy()
    }
}

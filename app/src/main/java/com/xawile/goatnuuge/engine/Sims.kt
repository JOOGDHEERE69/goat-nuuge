package com.xawile.goatnuuge.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager

data class Sim(val subId: Int, val slot: Int, val label: String)

/** The phone's SIMs and the call account to dial each one on. Needs READ_PHONE_STATE. */
object Sims {
    @SuppressLint("MissingPermission")
    fun active(context: Context): List<Sim> {
        if (!Guards.hasPhoneState(context)) return emptyList()
        return try {
            val sm = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
            (sm.activeSubscriptionInfoList ?: emptyList())
                .sortedBy { it.simSlotIndex }
                .map { info ->
                    val name = info.displayName?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                        ?: "SIM"
                    Sim(info.subscriptionId, info.simSlotIndex, "SIM ${info.simSlotIndex + 1} · $name")
                }
        } catch (e: Exception) {
            LogWriter.warn(context, "sim", "SIM list unavailable: ${e.javaClass.simpleName}")
            emptyList()
        }
    }

    fun isPresent(context: Context, subId: Int): Boolean = active(context).any { it.subId == subId }

    /**
     * The call account of [subId], so a dual-SIM phone doesn't ask which SIM
     * on every dial. Null when it can't be matched (the phone then decides).
     */
    @SuppressLint("MissingPermission")
    fun phoneAccount(context: Context, subId: Int): PhoneAccountHandle? {
        if (!Guards.hasPhoneState(context)) return null
        return try {
            val telecom = context.getSystemService(TelecomManager::class.java) ?: return null
            val handles = telecom.callCapablePhoneAccounts ?: return null
            if (Build.VERSION.SDK_INT >= 30) {
                val tm = context.getSystemService(TelephonyManager::class.java)
                handles.firstOrNull { tm?.getSubscriptionId(it) == subId }?.let { return it }
            }
            // Older phones: the handle's id is the subscription ID or the ICCID.
            val sm = context.getSystemService(SubscriptionManager::class.java)
            val info = sm?.getActiveSubscriptionInfo(subId)
            val iccId = info?.iccId.orEmpty()
            handles.firstOrNull { h ->
                h.id == subId.toString() || (iccId.isNotEmpty() && (h.id == iccId || h.id.startsWith(iccId) || iccId.startsWith(h.id)))
            } ?: handles.getOrNull(info?.simSlotIndex ?: -1)
        } catch (e: Exception) {
            LogWriter.warn(context, "sim", "Call account lookup failed: ${e.javaClass.simpleName}")
            null
        }
    }
}

package com.linflame.xposedsmscode.core.sim

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

object SimCardReader {

    data class SimCard(val slot: Int, val number: String?)

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_NUMBERS) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun read(context: Context): List<SimCard> {
        if (!hasPermission(context)) return emptyList()
        val result = linkedMapOf<Int, String>()
        try {
            val manager = context.getSystemService(SubscriptionManager::class.java)
            manager?.activeSubscriptionInfoList?.forEach { info ->
                val slot = info.simSlotIndex
                if (slot < 0) return@forEach
                val subscriptionNumber = runCatching { info.number.orEmpty().trim() }
                    .getOrDefault("")
                val usable = subscriptionNumber.ifEmpty {
                    runCatching {
                        context.getSystemService(TelephonyManager::class.java)
                            ?.createForSubscriptionId(info.subscriptionId)
                            ?.line1Number
                    }.getOrNull().orEmpty().trim()
                }
                if (usable.isNotEmpty() || !result.containsKey(slot)) {
                    result[slot] = usable
                }
            }
        } catch (_: Throwable) {
        }
        return result.map { (slot, value) -> SimCard(slot, value.takeIf { it.isNotEmpty() }) }
    }
}

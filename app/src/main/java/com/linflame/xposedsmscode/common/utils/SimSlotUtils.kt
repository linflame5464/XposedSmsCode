package com.linflame.xposedsmscode.common.utils

import android.content.Context
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst

object SimSlotUtils {

    const val UNKNOWN_SLOT = -1

    fun remarkKey(slot: Int): String? = when (slot) {
        0 -> PrefConst.KEY_SIM_SLOT1_REMARK
        1 -> PrefConst.KEY_SIM_SLOT2_REMARK
        else -> null
    }

    fun prefixKey(slot: Int): String? = when (slot) {
        0 -> PrefConst.KEY_SIM_SLOT1_PREFIX
        1 -> PrefConst.KEY_SIM_SLOT2_PREFIX
        else -> null
    }

    fun numberKey(slot: Int): String? = when (slot) {
        0 -> PrefConst.KEY_SIM_SLOT1_NUMBER
        1 -> PrefConst.KEY_SIM_SLOT2_NUMBER
        else -> null
    }

    fun remark(context: Context, slot: Int?): String {
        if (slot == null || slot < 0) return ""
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        return remarkKey(slot)?.let { prefs.getString(it, "") }.orEmpty().trim()
    }

    fun prefix(context: Context, slot: Int?): String {
        if (slot == null || slot < 0) return ""
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        return prefixKey(slot)?.let { prefs.getString(it, "") }.orEmpty().trim()
    }

    fun number(context: Context, slot: Int?): String {
        if (slot == null || slot < 0) return ""
        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        return numberKey(slot)?.let { prefs.getString(it, "") }.orEmpty().trim()
    }

    fun fullNumber(context: Context, slot: Int?): String {
        val p = prefix(context, slot)
        val n = number(context, slot)
        return if (n.isEmpty()) "" else p + n
    }

    fun label(context: Context, slot: Int?): String {
        if (slot == null || slot < 0) {
            return context.getString(R.string.sim_slot_unknown)
        }
        val custom = remark(context, slot)
        if (custom.isNotEmpty()) return custom
        val number = number(context, slot)
        if (number.isNotEmpty()) return number
        return when (slot) {
            0 -> context.getString(R.string.sim_slot_1)
            1 -> context.getString(R.string.sim_slot_2)
            else -> context.getString(R.string.sim_slot_number, slot + 1)
        }
    }

    /**
     * 将运营商返回的号码拆成 prefix + 本地号码。
     * 常见 +86 优先；其他国际区号按 1~3 位试探，避免把 +86 当成号码。
     */
    fun splitPrefix(raw: String?): Pair<String, String> {
        val text = raw.orEmpty().replace(" ", "").replace("-", "").trim()
        if (!text.startsWith("+")) return "" to text
        if (text.startsWith("+86") && text.length > 3) {
            return "+86" to text.substring(3)
        }
        for (split in 2..4) {
            if (text.length <= split) break
            val local = text.substring(split)
            if (local.length in 6..12) {
                return text.substring(0, split) to local
            }
        }
        return "" to text
    }
}

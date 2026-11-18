package com.linflame.xposedsmscode.common.utils

import android.content.Context
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.common.constant.PrefConst
import com.linflame.xposedsmscode.data.db.entity.SmsMsg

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
     * 当前插着的卡：slot -> 号码（系统读到的号码优先，其次用户配置的号码）。
     */
    fun activeSimNumbers(context: Context): Map<Int, String> =
        SimCardReader.read(context).associate { card ->
            val number = card.number?.takeIf { it.isNotBlank() }
                ?: fullNumber(context, card.slot)
            card.slot to number
        }

    private fun normalizeNumber(value: String?): String =
        value.orEmpty().filter { it.isDigit() }

    /** 号码比对：允许一方带/不带国家码（后缀匹配） */
    private fun sameNumber(a: String, b: String): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        if (a.length >= 7 && b.length >= 7 && (a.endsWith(b) || b.endsWith(a))) return true
        return false
    }

    /**
     * 记录的卡标识：以号码为身份（记录里存的是收到时的号码快照），
     * 没有号码时退回卡槽。用于筛选与分组，避免换槽后重新归类。
     */
    fun keyForRecord(record: SmsMsg): String {
        val full = record.simNumber?.trim().orEmpty()
        return if (full.isNotEmpty()) "num:$full" else "slot:${record.simSlot ?: UNKNOWN_SLOT}"
    }

    /**
     * 按号码取显示名：当前插着的卡用备注名（没有备注就用「卡1/卡2」），
     * 不在本机的卡统一显示「非本机SIM卡」。号码只在详情里展示。
     */
    fun labelForNumber(context: Context, fullNumber: String): String {
        if (fullNumber.isBlank()) return context.getString(R.string.sim_slot_unknown)
        val target = normalizeNumber(fullNumber)
        val active = activeSimNumbers(context)

        if (active.isEmpty()) {
            // 读不到当前卡（无权限/运营商未写入号码）时不下「非本机」结论，
            // 退回按号码反查备注，再退回号码本身。
            val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
            val remark = SimCardConfigStore.remarkForNumber(prefs, fullNumber)
            return remark.ifEmpty { fullNumber }
        }

        val slot = active.entries
            .firstOrNull { sameNumber(normalizeNumber(it.value), target) }
            ?.key
            ?: return context.getString(R.string.sim_not_present)

        val prefs = context.getSharedPreferences(PrefConst.PREF_NAME, Context.MODE_PRIVATE)
        val remark = remark(context, slot).ifBlank {
            SimCardConfigStore.remarkForNumber(prefs, fullNumber)
        }
        if (remark.isNotEmpty()) return remark
        return when (slot) {
            0 -> context.getString(R.string.sim_slot_1)
            1 -> context.getString(R.string.sim_slot_2)
            else -> context.getString(R.string.sim_slot_number, slot + 1)
        }
    }

    /**
     * 记录的显示标签：优先用记录里存的号码判断这张卡现在在不在本机。
     * 老记录没有号码时退回按卡槽显示。
     */
    fun labelForRecord(context: Context, record: SmsMsg): String {
        val full = record.simNumber?.trim().orEmpty()
        if (full.isNotEmpty()) return labelForNumber(context, full)
        return label(context, record.simSlot)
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

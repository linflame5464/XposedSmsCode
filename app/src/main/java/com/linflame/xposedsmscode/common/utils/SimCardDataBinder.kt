package com.linflame.xposedsmscode.common.utils

import android.content.Context
import com.linflame.xposedsmscode.data.db.DBManager
import com.linflame.xposedsmscode.data.db.entity.SmsMsg

/**
 * 把当前的 SIM 卡号码写回历史记录。
 * - 已设置号码后，按已有 simSlot 补全旧记录的 simNumber；
 * - 手动归类时同时写入 slot 和号码。
 */
object SimCardDataBinder {

    fun fullNumber(context: Context, slot: Int): String {
        val prefix = SimSlotUtils.prefix(context, slot)
        val number = SimSlotUtils.number(context, slot)
        return if (number.isEmpty()) "" else prefix + number
    }

    /**
     * 为已有卡槽的历史记录补全号码；不覆盖已经存在的号码。
     */
    fun bindExisting(context: Context, slots: List<Int> = listOf(0, 1)): Int {
        val db = DBManager.get(context)
        val records = db.queryAllSmsMsg()
        val changed = mutableListOf<SmsMsg>()
        slots.forEach { slot ->
            val full = fullNumber(context, slot)
            if (full.isEmpty()) return@forEach
            records.forEach { record ->
                if (record.simSlot == slot && record.simNumber.isNullOrBlank()) {
                    record.simNumber = full
                    changed.add(record)
                }
            }
        }
        if (changed.isNotEmpty()) db.updateSmsMsgList(changed)
        return changed.size
    }

    /**
     * 手动归类选中的记录；slot 为 null 时清除归类。
     */
    fun assign(context: Context, records: List<SmsMsg>, slot: Int?): Int {
        if (records.isEmpty()) return 0
        val full = slot?.let { fullNumber(context, it) }.orEmpty()
        records.forEach { record ->
            if (slot == null) {
                record.simSlot = null
                record.subId = null
                record.simNumber = null
            } else {
                record.simSlot = slot
                record.subId = null
                record.simNumber = full.ifEmpty { null }
            }
        }
        DBManager.get(context).updateSmsMsgList(records)
        return records.size
    }
}

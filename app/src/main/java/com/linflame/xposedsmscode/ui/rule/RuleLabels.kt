package com.linflame.xposedsmscode.ui.rule

import android.content.Context
import com.linflame.xposedsmscode.R
import com.linflame.xposedsmscode.core.sms.RuleDefaults
import com.linflame.xposedsmscode.data.db.entity.SmsCodeRule

// Default labels follow the app language. User-entered names and descriptions are never translated.
internal fun SmsCodeRule.displayName(context: Context): String = name.orEmpty().ifBlank {
    when (kind) {
        RuleDefaults.CHINESE -> context.getString(R.string.rule_chinese)
        RuleDefaults.INTERNATIONAL -> context.getString(R.string.rule_international)
        RuleDefaults.WHATSAPP -> context.getString(R.string.rule_whatsapp)
        RuleDefaults.BANK -> context.getString(R.string.rule_bank)
        RuleDefaults.CARRIER -> context.getString(R.string.rule_carrier)
        RuleDefaults.PORTAL -> context.getString(R.string.rule_portal)
        RuleDefaults.MAIL -> context.getString(R.string.rule_mail)
        RuleDefaults.MULTILINGUAL -> context.getString(R.string.rule_multilingual)
        RuleDefaults.FALLBACK -> context.getString(R.string.rule_fallback)
        else -> listOfNotNull(company?.takeIf { it.isNotBlank() }, codeKeyword?.takeIf { it.isNotBlank() })
            .joinToString(" · ").ifBlank { context.getString(R.string.custom_rule) }
    }
}

internal fun SmsCodeRule.explanation(context: Context): String = description.orEmpty().ifBlank {
    when (kind) {
        RuleDefaults.CHINESE -> context.getString(R.string.rule_chinese_explanation)
        RuleDefaults.INTERNATIONAL -> context.getString(R.string.rule_international_explanation)
        RuleDefaults.WHATSAPP -> context.getString(R.string.rule_whatsapp_explanation)
        RuleDefaults.BANK -> context.getString(R.string.rule_bank_explanation)
        RuleDefaults.CARRIER -> context.getString(R.string.rule_carrier_explanation)
        RuleDefaults.PORTAL -> context.getString(R.string.rule_portal_explanation)
        RuleDefaults.MAIL -> context.getString(R.string.rule_mail_explanation)
        RuleDefaults.MULTILINGUAL -> context.getString(R.string.rule_multilingual_explanation)
        RuleDefaults.FALLBACK -> context.getString(R.string.rule_fallback_explanation)
        else -> if (company.isNullOrBlank()) context.getString(R.string.rule_literal_explanation, codeKeyword)
            else context.getString(R.string.rule_company_explanation, company, codeKeyword)
    }
}

internal fun SmsCodeRule.matchSummary(context: Context): String {
    val order = context.getString(R.string.rule_priority_value, priority)
    if (!RuleDefaults.isBuiltIn(kind)) return order
    val global = RuleDefaults.usesGlobalKeywords(kind) && codeKeyword.isEmpty()
    val trigger = context.getString(if (global) R.string.rule_global_trigger else R.string.rule_own_trigger)
    return "$order · $trigger"
}

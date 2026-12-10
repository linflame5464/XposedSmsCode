package com.linflame.xposedsmscode.ui.screen.common

import android.content.Context

/**
 * 多语言 Release 说明。
 *
 * 说明格式：
 * ```
 * <!-- lang:zh-CN -->
 * ...
 * <!-- lang:zh-TW -->
 * ...
 * <!-- lang:en -->
 * ...
 * ```
 * 没有语言标记时原样返回，兼容旧 Release。
 */
fun localizedReleaseNotes(context: Context, body: String): String {
    val locale = context.resources.configuration.locales[0]
    val tag = when {
        locale.language == "zh" &&
                (locale.country == "TW" || locale.country == "HK" || locale.country == "MO") -> "zh-TW"

        locale.language == "zh" -> "zh-CN"
        locale.language == "en" -> "en"
        else -> locale.language
    }
    return pickLocalizedSection(body, tag)
}

internal fun pickLocalizedSection(body: String, languageTag: String): String {
    val marker = Regex("<!--\\s*lang:([A-Za-z0-9-]+)\\s*-->")
    val matches = marker.findAll(body).toList()
    if (matches.isEmpty()) return body

    val sections = matches.mapIndexed { index, match ->
        val start = match.range.last + 1
        val end = if (index + 1 < matches.size) matches[index + 1].range.first else body.length
        match.groupValues[1] to body.substring(start, end).trim()
    }

    val normalized = languageTag.lowercase()
    val language = normalized.substringBefore('-')
    return sections.firstOrNull { it.first.equals(normalized, ignoreCase = true) }?.second
        ?: sections.firstOrNull { it.first.startsWith(language, ignoreCase = true) }?.second
        ?: sections.firstOrNull { it.first.equals("en", ignoreCase = true) }?.second
        ?: sections.first().second
}

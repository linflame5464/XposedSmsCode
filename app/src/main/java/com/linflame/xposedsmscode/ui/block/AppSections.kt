package com.linflame.xposedsmscode.ui.block

import android.icu.text.Transliterator
import java.text.Normalizer

/** 应用首字母分组：英文取首字母，中文转拼音首字母，数字和符号归入 #。 */
internal object AppSections {

    val letters: List<Char> = ('A'..'Z').toList() + '#'

    private val cache = HashMap<Char, Char>()
    private val transliterator: Transliterator? by lazy {
        runCatching { Transliterator.getInstance("Han-Latin") }.getOrNull()
    }

    fun of(label: String): Char {
        val first = label.trim().firstOrNull() ?: return '#'
        if (first in '0'..'9' || first == '#') return '#'
        if (first.code < 128) {
            return if (first.isLetter()) first.uppercaseChar() else '#'
        }
        synchronized(cache) {
            cache[first]?.let { return it }
            val latin = runCatching {
                transliterator?.transliterate(first.toString()).orEmpty()
            }.getOrDefault("")
            val plain = Normalizer.normalize(latin, Normalizer.Form.NFD)
            val letter = plain.firstOrNull { it in 'a'..'z' || it in 'A'..'Z' }
                ?.uppercaseChar() ?: '#'
            cache[first] = letter
            return letter
        }
    }
}


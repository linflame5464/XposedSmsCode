package com.linflame.xposedsmscode.ui.block

import android.icu.text.AlphabeticIndex
import android.icu.text.Transliterator
import android.os.Build
import androidx.annotation.RequiresApi
import java.text.Normalizer
import java.util.Locale

/** 应用首字母分组：英文取首字母，中文转拼音首字母，数字和符号归入 #。 */
internal object AppSections {

    val letters: List<Char> = ('A'..'Z').toList() + '#'

    private val cache = HashMap<Char, Char>()
    private val index by lazy {
        AlphabeticIndex<Unit>(Locale.SIMPLIFIED_CHINESE).addLabels(Locale.ENGLISH).buildImmutableIndex()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private object HanLatin {
        private val transliterator by lazy { Transliterator.getInstance("Han-Latin") }

        fun convert(value: String): String = transliterator.transliterate(value)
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    HanLatin.convert(first.toString())
                } else {
                    index.getBucket(index.getBucketIndex(label.trim())).label
                }
            }.getOrDefault("")
            val plain = Normalizer.normalize(latin, Normalizer.Form.NFD)
            val letter = plain.firstOrNull { it in 'a'..'z' || it in 'A'..'Z' }
                ?.uppercaseChar() ?: '#'
            cache[first] = letter
            return letter
        }
    }
}


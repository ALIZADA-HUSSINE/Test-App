package com.example.core

import java.text.Normalizer

/**
 * Offline Unicode-aware script detection and text normalization for
 * Persian, Dari, English, and mixed-language academic textbooks.
 */
object LanguageUtils {

    private val PERSIAN_SPECIFIC_CHARS = setOf('پ', 'چ', 'ژ', 'گ', 'ک', 'ی')
    private val DARI_LEXICON = listOf(
        "کیمیا", "فزیک", "ساینس", "پوهنتون", "مکتب", "صنف", "صفحه", "تیوری",
        "معادله", "عنصر", "مرکب", "مالیکول", "حجره", "هسته", "تحقیق", "تشریح",
    )
    private val PERSIAN_LEXICON = listOf(
        "شیمی", "فیزیک", "دانشگاه", "مدرسه", "فصل", "تعریف", "فرمول", "واکنش",
        "سلول", "هسته", "مولکول", "عنصر", "بنابراین", "زیرا", "استثنا", "توضیح",
    )

    fun isArabicOrPersianChar(ch: Char): Boolean {
        val code = ch.code
        return code in 0x0600..0x06FF ||
            code in 0x0750..0x077F ||
            code in 0xFB50..0xFDFF ||
            code in 0xFE70..0xFEFF
    }

    fun isRtlText(text: String): Boolean {
        var rtlCount = 0
        var ltrCount = 0
        for (ch in text) {
            when {
                isArabicOrPersianChar(ch) -> rtlCount++
                ch in 'A'..'Z' || ch in 'a'..'z' -> ltrCount++
            }
        }
        return rtlCount > 0 && rtlCount >= ltrCount * 0.45
    }

    fun detectLanguage(text: String): ScriptLanguage {
        var rtlCount = 0
        var ltrCount = 0
        var hasPersianSpecific = false
        for (ch in text) {
            when {
                isArabicOrPersianChar(ch) -> {
                    rtlCount++
                    if (ch in PERSIAN_SPECIFIC_CHARS) hasPersianSpecific = true
                }
                ch in 'A'..'Z' || ch in 'a'..'z' -> ltrCount++
            }
        }
        val total = (rtlCount + ltrCount).coerceAtLeast(1)
        val rtlRatio = rtlCount.toFloat() / total
        return when {
            rtlRatio > 0.70f -> {
                val dariHits = DARI_LEXICON.count { text.contains(it) }
                val persianHits = PERSIAN_LEXICON.count { text.contains(it) }
                if (dariHits > persianHits) ScriptLanguage.DARI
                else if (hasPersianSpecific || persianHits > 0) ScriptLanguage.PERSIAN
                else ScriptLanguage.PERSIAN
            }
            rtlRatio in 0.25f..0.70f -> {
                if (rtlRatio >= 0.48f) ScriptLanguage.MIXED_RTL else ScriptLanguage.MIXED_LTR
            }
            else -> ScriptLanguage.ENGLISH
        }
    }

    /**
     * Normalizes Arabic presentation forms, kaf/yeh variants, Persian/Arabic digits,
     * and preserves ZWNJ (\u200C) critical for Persian/Dari orthography.
     */
    fun normalizeText(raw: String): String {
        val compat = Normalizer.normalize(raw, Normalizer.Form.NFKC)
        val sb = StringBuilder(compat.length)
        for (ch in compat) {
            when (ch) {
                '\u064A', '\u0649', '\u06D0', '\u06D1' -> sb.append('\u06CC') // ی
                '\u0643', '\u06AA' -> sb.append('\u06A9') // ک
                '\u0629', '\u06C0' -> sb.append('\u0647') // ه
                '\u0623', '\u0625', '\u0622' -> sb.append('\u0627') // ا
                '\u0640' -> Unit // remove tatweel kashida
                '\u00A0', '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E' -> sb.append(' ')
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
            .replace(Regex("[ \t]+"), " ")
            .replace(Regex("\r\n|\r"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun normalizeForComparison(text: String): String {
        return normalizeText(text)
            .lowercase()
            .replace(Regex("[\\u064B-\\u065F]"), "") // strip Arabic diacritics
            .replace(Regex("[^\\p{L}\\p{N}\\s\\u200C]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun tokenize(text: String): List<String> {
        return normalizeForComparison(text)
            .split(' ', '\u200C')
            .map { it.trim() }
            .filter { it.length >= 2 }
    }

    fun containsFormulaMarkers(text: String): Boolean {
        val formulaChars = listOf("=", "±", "√", "∫", "∑", "Δ", "→", "⇌", "×", "÷", "²", "³", "^", "π", "λ", "μ", "α", "β")
        return formulaChars.any { text.contains(it) } ||
            Regex("""\b[A-Za-z]\s*=\s*[\dA-Za-z.+\-*/^()]+""").containsMatchIn(text) ||
            Regex("""\b[A-Z][a-z]?\d+\b""").containsMatchIn(text)
    }

    fun isTrivialStopword(word: String): Boolean = word in STOPWORDS

    private val STOPWORDS = setOf(
        // English
        "the", "and", "for", "that", "this", "with", "from", "are", "was", "were", "have",
        "has", "had", "not", "but", "they", "their", "which", "when", "where", "will",
        "can", "into", "more", "than", "then", "also", "such", "only", "been", "being",
        "between", "about", "after", "before", "because", "while", "during", "through",
        "under", "over", "each", "other", "both", "some", "many", "most", "very", "used",
        "does", "done", "its", "one", "two", "three", "page", "figure", "table", "chapter",
        // Persian / Dari
        "در", "از", "به", "با", "که", "این", "آن", "است", "بود", "شد", "شود", "شده",
        "می", "های", "ها", "برای", "تا", "بر", "یا", "اما", "ولی", "اگر", "چون", "زیرا",
        "هم", "نیز", "پس", "هر", "همه", "یک", "دو", "سه", "دارد", "دارند", "کرد", "کند",
        "کنند", "را", "وی", "او", "ما", "شما", "آنها", "اینها", "خود", "بین", "روی",
        "زیر", "مورد", "طور", "قسم", "شکل", "جدول", "صفحه", "فصل", "درس", "تمرین", "فعالیت",
    )
}

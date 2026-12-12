package com.qingyu.inputmethod.util

object DoublePinYinUtils {
    val double_pinyin_abc = mapOf(
        'a' to "zh",
        'e' to "ch",
        'v' to "sh",
        ';' to "ing",
    )
    val double_pinyin_ziguang = mapOf(
        'u' to "zh",
        'a' to "ch",
        'i' to "sh",
        ';' to "ing",
    )
    val double_pinyin_ls17 = mapOf(
        'z' to "zh",
        'c' to "ch",
        's' to "sh",
    )
    val double_pinyin = mapOf(
        'v' to "zh",
        'i' to "ch",
        'u' to "sh",
        ';' to "ing",
    )

    val doublePinyinMap = mapOf(
        "double_pinyin_abc" to double_pinyin_abc,
        "double_pinyin_ziguang" to double_pinyin_ziguang,
        "double_pinyin_ls17" to double_pinyin_ls17,
    )

    fun getDoublePinYinComposition(rimeSchema: String, composition: String, comment: String): String {
        val layout = doublePinyinMap[rimeSchema] ?: double_pinyin
        val keys = composition.filter { it.code <= 0xFF }
        val readings = comment.split('\'')
        return buildString {
            append(composition.filter { it.code > 0xFF })
            if (comment.isEmpty()) {
                for (key in keys) append(layout[key] ?: key.toString())
                return@buildString
            }
            for ((index, segment) in keys.split('\'').withIndex()) {
                if (segment.isEmpty()) continue
                val sound = readings.getOrNull(index).orEmpty()
                when {
                    sound.isEmpty() -> append(segment)
                    segment.length == 1 -> append(layout[segment[0]] ?: sound.first().toString())
                    segment.length == 2 || segment.all { it.isLowerCase() } -> append(sound)
                    else -> {
                        append(sound)
                        for (key in segment.drop(2)) append(layout[key] ?: key.toString())
                    }
                }
                append('\'')
            }
        }
    }
}

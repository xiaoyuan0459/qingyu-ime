package com.qingyu.inputmethod

import com.qingyu.inputmethod.FuzzySpellingGate.Encoder

/** 一页候选共用同一输入、键位和开关。翻页或换方案后不复用输入相关状态。 */
internal class SpellingMatcher(
    val compact: String,
    val groups: Set<String>,
    val encode: Encoder,
) {
    private val exact = Options(emptySet())
    private val enabled = if (groups.isEmpty()) exact else Options(groups)
    private val all = if (groups == FuzzySpellingGate.allGroups) enabled else Options(FuzzySpellingGate.allGroups)
    private val corrections = HashMap<String, List<String>>()

    fun forms(sound: String, allGroups: Boolean): Set<String> =
        (if (allGroups) all else enabled).forms(sound)

    fun exact(reading: List<String>) = paths(reading, exact) != 0
    fun enabled(reading: List<String>) = paths(reading, enabled) != 0
    fun anyGroup(reading: List<String>) = paths(reading, all) != 0
    fun usesCorrection(reading: List<String>) = paths(reading, all, true) and CORRECTED != 0
    fun covers(comment: String) = paths(FuzzySpellingGate.readingSyllables(comment), all, true) != 0

    private inner class Options(private val groups: Set<String>) {
        private val cache = HashMap<String, List<String>>()
        private val rewritten = HashMap<String, Set<String>>()

        fun forms(sound: String) = rewritten.getOrPut(sound) {
            FuzzySpellingGate.forms(sound, groups)
        }

        fun sources(sound: String): Set<String> {
            val result = FuzzySpellingGate.baseForms(sound).toMutableSet()
            if (groups.isNotEmpty()) result += forms(sound)
            return result
        }

        fun normal(sound: String) = cache.getOrPut(sound) {
            buildSet {
                for (form in sources(sound)) {
                    add(encode.encode(form))
                    for (prefix in FuzzySpellingGate.abbreviationPrefixes(form)) add(encode.encode(prefix))
                }
            }.toList()
        }
    }

    private fun corrected(sound: String) = corrections.getOrPut(sound) {
        buildSet {
            for (form in all.sources(sound)) {
                for (variant in SpellingCorrectionGate.variants[form].orEmpty()) add(encode.encode(variant))
            }
        }.toList()
    }

    // 每个位置的两位分别表示存在普通路径、存在至少一次纠错的路径。
    // 每条边至少消费一个键，按位置倒序更新时不会在同一轮多消费一个音节。
    private fun paths(reading: List<String>, options: Options, allowCorrection: Boolean = false): Int {
        if (reading.isEmpty() || reading.size > compact.length) return 0
        val states = IntArray(compact.length + 1)
        states[0] = PLAIN
        var last = 0
        for (sound in reading) {
            val normal = options.normal(sound)
            val variants = if (allowCorrection) corrected(sound) else emptyList()
            var next = -1
            for (start in last downTo 0) {
                val state = states[start]
                if (state == 0) continue
                states[start] = 0
                next = maxOf(next, advance(states, start, state, normal))
                if (variants.isNotEmpty()) next = maxOf(next, advance(states, start, CORRECTED, variants))
            }
            if (next < 0) return 0
            last = next
        }
        return states[compact.length]
    }

    private fun advance(states: IntArray, start: Int, mask: Int, forms: List<String>): Int {
        var last = -1
        for (form in forms) {
            if (form.isEmpty() || form.length > compact.length - start) continue
            if (compact.regionMatches(start, form, 0, form.length, ignoreCase = true)) {
                val end = start + form.length
                states[end] = states[end] or mask
                last = maxOf(last, end)
            }
        }
        return last
    }

    private companion object {
        const val PLAIN = 1
        const val CORRECTED = 2
    }
}

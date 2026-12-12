package com.qingyu.inputmethod.util

/** 同一读音可能对应多个键码，选音与撤销必须沿用展示时的那一条。 */
internal data class PinyinChoice(val reading: String, val keys: String)

internal fun List<PinyinChoice>.labels(): Array<String> = Array(size) { this[it].reading }

internal class PinyinTable(entries: Map<String, List<String>>) {
    private val maxLength = entries.keys.maxOf { it.length }
    private val byCode = HashMap<String, List<PinyinChoice>>(entries.size)
    private val canonical = HashMap<String, String>()

    init {
        for ((code, readings) in entries) {
            val choices = ArrayList<PinyinChoice>()
            for (reading in readings) {
                choices += PinyinChoice(reading, code)
                // 仅供没有按键上下文的自检使用。多码时固定取字典序最小的码。
                val previous = canonical[reading]
                if (previous == null || code < previous) canonical[reading] = code
            }
            byCode[code] = choices
        }
        // 只缓存内置表的有限前缀，不缓存用户输入。短码不一定逐级存在。
        for (code in entries.keys.sortedBy { it.length }) {
            if (code.length > 1) byCode[code] = byCode.getValue(code) + prefixes(code.dropLast(1))
        }
    }

    fun canonicalCode(reading: String?): String = canonical[reading].orEmpty()

    fun prefixes(sequence: String?): List<PinyinChoice> {
        if (sequence == null) return emptyList()
        for (length in minOf(maxLength, sequence.length) downTo 1) {
            byCode[sequence.substring(0, length)]?.let { return it }
        }
        return emptyList()
    }
}

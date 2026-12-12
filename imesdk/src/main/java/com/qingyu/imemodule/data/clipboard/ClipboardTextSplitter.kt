package com.qingyu.imemodule.data.clipboard

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * 剪切板文本切分：按词（Big Bang 式）或逐字，且**不丢任何字符**——空白、标点、
 * emoji 组合序列都会原样保留为片段，用户点哪段就上屏哪段。
 *
 * 按词模式不再用 `BreakIterator`：它对中国大陆中文没有词典，只能按标点切，
 * 结果是「整段一个片段」或「逐字」。这里改成自带词表（[ChineseLexicon]）+ DAG
 * 最大概率路径，和 jieba 同一种算法，切出来是真正的词。
 */
internal object ClipboardTextSplitter {
    data class Result(val parts: List<String>, val limited: Boolean)

    private const val MAX_ANALYZED_LENGTH = 20000
    private const val MAX_PARTS = 512
    private const val MAX_WORD = 6

    suspend fun split(text: String, characters: Boolean, lexicon: ChineseLexicon): Result {
        if (text.isEmpty()) return Result(emptyList(), false)
        val scope = currentCoroutineContext()
        val parts = ArrayList<String>()
        val limit = minOf(text.length, MAX_ANALYZED_LENGTH)
        var i = 0

        while (i < limit && parts.size < MAX_PARTS - 1) {
            scope.ensureActive()
            val codePoint = text.codePointAt(i)
            if (!characters && isHan(codePoint)) {
                val end = hanRunEnd(text, i, limit)
                i = appendHan(text, i, end, lexicon, parts)
                continue
            }
            var end = clusterEnd(text, i, limit)
            if (!characters && Character.isLetterOrDigit(codePoint)) {
                var decimal = false
                while (end < limit) {
                    val cp = text.codePointAt(end)
                    if (cp == '.'.code && !decimal && end + 1 < limit &&
                        Character.isDigit(text.codePointBefore(end)) && Character.isDigit(text.codePointAt(end + 1))) {
                        decimal = true
                    } else if (!Character.isLetterOrDigit(cp) || isHan(cp)) break
                    end = clusterEnd(text, end, limit)
                }
            }
            parts.add(text.substring(i, end))
            i = end
        }

        // 最后一格永远留给尚未拆分的原文，包括长的连续汉字段。
        if (i < text.length) parts.add(text.substring(i))
        return Result(parts, i < text.length)
    }

    private fun isHan(codePoint: Int): Boolean =
        codePoint in 0x3400..0x4DBF || codePoint in 0x4E00..0x9FFF ||
            codePoint in 0xF900..0xFAFF || codePoint in 0x20000..0x2FA1F

    private fun hanRunEnd(text: String, start: Int, limit: Int): Int {
        var end = start
        while (end < limit) {
            val cp = text.codePointAt(end)
            if (!isHan(cp)) break
            end += Character.charCount(cp)
        }
        return end
    }

    /**
     * 从 [start] 起的一个字素簇边界：emoji 的 ZWJ 序列、变体选择符、组合记号、
     * 旗帜对都不会被切开，否则上屏会变成半个表情。
     */
    private fun clusterEnd(text: String, start: Int, limit: Int): Int {
        var end = start + Character.charCount(text.codePointAt(start))
        while (end < limit) {
            val cp = text.codePointAt(end)
            val previous = text.codePointBefore(end)
            val joins = when {
                Character.isHighSurrogate(text[end - 1]) && Character.isLowSurrogate(text[end]) -> true
                previous == '\r'.code && cp == '\n'.code -> true
                previous == 0x200D || cp == 0x200D -> true
                cp in 0xFE00..0xFE0F || cp in 0xE0100..0xE01EF || cp in 0x1F3FB..0x1F3FF -> true
                cp in 0x1F1E6..0x1F1FF && previous in 0x1F1E6..0x1F1FF ->
                    text.codePointCount(start, end) % 2 == 1
                else -> when (Character.getType(cp)) {
                    Character.NON_SPACING_MARK.toInt(),
                    Character.COMBINING_SPACING_MARK.toInt(),
                    Character.ENCLOSING_MARK.toInt() -> true
                    else -> false
                }
            }
            if (!joins) break
            end += Character.charCount(cp)
        }
        return end
    }

    /** 从右向左直接计算最佳后缀，省去逐字建图和二次查词。平分时仍优先短词。 */
    private suspend fun appendHan(
        text: String, start: Int, end: Int, lexicon: ChineseLexicon, parts: MutableList<String>,
    ): Int {
        val scope = currentCoroutineContext()
        val n = end - start
        val score = DoubleArray(n + 1)
        val next = IntArray(n)
        var i = n
        while (i > 0) {
            if (i % 256 == 0) scope.ensureActive()
            val singleEnd = i
            i -= Character.charCount(text.codePointBefore(start + i))
            next[i] = singleEnd
            score[i] = lexicon.singleCharLogProbability() + score[singleEnd]
            for (j in singleEnd + 1..minOf(i + MAX_WORD, n)) {
                if (j < n && Character.isLowSurrogate(text[start + j])) continue
                val logP = lexicon.logProbability(text.substring(start + i, start + j)) ?: continue
                val value = logP + score[j]
                if (value > score[i]) {
                    score[i] = value
                    next[i] = j
                }
            }
        }
        while (i < n && parts.size < MAX_PARTS - 1) {
            parts.add(text.substring(start + i, start + next[i]))
            i = next[i]
        }
        return start + i
    }
}

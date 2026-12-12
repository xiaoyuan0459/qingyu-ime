package com.qingyu.inputmethod

import com.qingyu.inputmethod.core.Candidate

/**
 * 候选来源重排。
 *
 * 相邻键纠错表让「错一个邻键」的读音也能命中本码。它和模糊音、简拼叠加后，`yuanl`
 * 这类本身能精确拼出的码会被 `yua'nl`（华丽）这样的纠错串抢到前面。这里只在**本页
 * 存在精确拼写候选**时，把「必须借助纠错表才能命中」的候选稳定地移到后面：
 *
 * - 没有任何精确候选的错码（如 `xhong`）保持引擎排序，纠错仍然生效；
 * - 模糊音是用户主动开启的来源，不参与降权，原有排序不变；
 * - 候选的引擎下标仍按原页位置钉在 [Candidate.engineIndex] 上，移动只影响展示顺序。
 *
 * 精确性按读音的完整写法/简拼写法与去分隔符后的输入整串匹配。双拼、笔画等方案没有
 * 对应的读音到键码换算，匹配不到精确候选时本类原样返回，不改变它们的排序。
 */
internal object CandidateSpellingRanker {

    fun reorder(
        page: List<Candidate>,
        typed: String,
        enabledFuzzyGroups: Set<String>,
        encode: FuzzySpellingGate.Encoder,
    ): List<Candidate> = reorder(page, SpellingMatcher(FuzzySpellingGate.parseTyped(typed).compact, enabledFuzzyGroups, encode))

    fun reorder(page: List<Candidate>, matcher: SpellingMatcher): List<Candidate> {
        if (page.size < 2 || SpellingCorrectionGate.variants.isEmpty() || matcher.compact.isEmpty()) return page
        val readings = page.map { FuzzySpellingGate.readingSyllables(it.comment) }
        if (readings.none(matcher::exact)) return page

        // 只稳定后移必须靠纠错表命中的候选。原生整词恢复已有独立保护，不能二次降权。
        val delayed = BooleanArray(page.size) { i ->
            !page[i].isSpellingCorrection && !matcher.enabled(readings[i]) && matcher.usesCorrection(readings[i])
        }
        if (delayed.none { it }) return page
        return buildList(page.size) {
            for (i in page.indices) if (!delayed[i]) add(page[i])
            for (i in page.indices) if (delayed[i]) add(page[i])
        }
    }

    fun coversInput(comment: String, compact: String, encode: FuzzySpellingGate.Encoder): Boolean =
        SpellingMatcher(compact, emptySet(), encode).covers(comment)
}

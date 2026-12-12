package com.qingyu.inputmethod.util

object QwertyPinYinUtils {
    /**
     * 组合串的展示形态：逐音节换成候选注释里的真实读音，音节之间用 `'` 断开
     * （`zong` 配上注释 `zhong` 显示成 `z'ong`）。
     *
     * `'` 只在两段内容之间加：串首没有可分隔的内容，凭空多一个 `'` 看起来就像输入法自己
     * 塞了个分词符（候选读音与输入对不上时必现，比如模糊音命中的首条候选）。
     */
    fun getQwertyComposition(composition: String, comment: String): String {
        if (comment.isEmpty()) return composition
        val readings = comment.split('\'')
        val hint = StringBuilder(composition.filter { it.code > 0xFF })
        fun part(text: String) {
            if (text.isEmpty()) return
            if (hint.isNotEmpty()) hint.append('\'')
            hint.append(text)
        }
        // 注释可能只覆盖首选词，不能用 zip 截掉后面的输入段。
        val segments = composition.filter { it.code <= 0xFF }.split('\'')
        for ((index, keys) in segments.withIndex()) {
            val common = keys.commonPrefixWith(readings.getOrNull(index).orEmpty())
            part(common)
            part(keys.drop(common.length))
        }
        if (composition.endsWith("'") && hint.isNotEmpty() && !hint.endsWith("'")) hint.append('\'')
        return hint.toString()
    }
}

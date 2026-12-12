package com.qingyu.imemodule.keyboard.container

import com.qingyu.imemodule.database.ImeDataRepository
import com.qingyu.imemodule.database.entry.SideSymbol

/** 面板关闭后的写库可能晚到。只在点选左列后冻结本次排列，重显时重新跟随。 */
internal class LeftPinyinSymbols(
    private val seed: () -> List<SideSymbol> = { ImeDataRepository.sideSymbols("pinyin") },
    private val recent: () -> List<String> = { ImeDataRepository.recentSymbols().map { it.symbol } },
) {
    var symbols: List<SideSymbol> = emptyList()
        private set
    private var frozen = false

    fun show() {
        frozen = false
        onDataChanged()
    }

    fun freeze() { frozen = true }

    fun onDataChanged() {
        if (frozen) return
        val defaults = seed()
        val latest = recent()
        symbols = if (latest.isEmpty()) defaults else {
            (latest + defaults.map { it.symbolValue }).distinct().take(4).map { SideSymbol(it, it) }
        }
    }
}

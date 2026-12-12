package com.qingyu.imemodule.keyboard

import com.qingyu.imemodule.database.entry.SideSymbol
import com.qingyu.imemodule.keyboard.container.LeftPinyinSymbols
import org.junit.Assert.assertEquals
import org.junit.Test

class LeftPinyinSymbolsPropertiesTest {
    @Test fun lateSnapshotsFollowUntilSelectionRegardlessOfEventOrder() {
        val seed = (0..5).map { SideSymbol("label$it", "s$it") }
        // 穷举 7 步的重显、点选和异步修订。模型按最近一次重显与点选的时间判定。
        for (trace in 0 until 2187) {
            var latest = emptyList<String>()
            val left = LeftPinyinSymbols({ seed }, { latest })
            var shown = -1
            var clicked = -2
            var expected = seed
            left.show()
            var rest = trace
            repeat(7) { step ->
                when (rest % 3) {
                    0 -> { shown = step; left.show() }
                    1 -> { clicked = step; left.freeze() }
                    2 -> {
                        latest = listOf("r$step", "r$step", "s1")
                        left.onDataChanged()
                    }
                }
                if (shown > clicked) {
                    expected = if (latest.isEmpty()) seed else listOf(latest.first(), "s1", "s0", "s2")
                        .map { SideSymbol(it, it) }
                }
                assertEquals("trace=$trace step=$step", expected, left.symbols)
                rest /= 3
            }
        }
    }
}

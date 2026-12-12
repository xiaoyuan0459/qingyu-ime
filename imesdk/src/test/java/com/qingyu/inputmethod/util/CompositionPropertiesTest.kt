package com.qingyu.inputmethod.util

import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class CompositionPropertiesTest {
    @Test fun qwertyAnnotationsNeverRemoveLettersOrCreateEmptySyllables() {
        val random = Random(1212)
        val syllables = listOf("ni", "hao", "zhong", "zong", "a", "n", "x")
        repeat(4096) {
            val confirmed = if (random.nextBoolean()) "字" else ""
            val pending = if (random.nextBoolean()) "'" else ""
            val keys = List(random.nextInt(1, 7)) { syllables.random(random) }.joinToString("'")
            val comment = List(random.nextInt(1, 7)) { syllables.random(random) }.joinToString("'")
            val input = confirmed + keys + pending
            val hint = QwertyPinYinUtils.getQwertyComposition(input, comment)
            assertEquals(input.replace("'", ""), hint.replace("'", ""))
            assertFalse(hint.startsWith("'") || "''" in hint)
            assertEquals(pending.isNotEmpty(), hint.endsWith("'"))
        }
    }

    @Test fun doublePinyinInitialsAgreeWithEachSchemasDerivations() {
        for (layout in listOf("double_pinyin_abc", "double_pinyin_ziguang")) {
            val schema = File("src/main/assets/rime/build/$layout.schema.yaml").readText()
            val mappings = Regex("""derive/\^([zcs]h)/([a-z])/""").findAll(schema).toList()
            assertEquals(3, mappings.size)
            for (rule in mappings) {
                val (sound, key) = rule.destructured
                assertEquals("$sound'", DoublePinYinUtils.getDoublePinYinComposition(layout, key, sound + "a"))
            }
        }
    }

    @Test fun doublePinyinPreservesConfirmedTextAndUnannotatedSuffixes() {
        for (layout in listOf("double_pinyin_abc", "double_pinyin_ziguang", "double_pinyin_ls17")) {
            for (key in 'b'..'z') {
                fun hint(keys: String, reading: String) =
                    DoublePinYinUtils.getDoublePinYinComposition(layout, keys, reading)
                assertEquals("字" + hint(key.toString(), ""), hint("字$key", ""))
                assertEquals("ni'$key'", hint("ni'$key", "ni"))
                assertEquals("ni'$key'", hint("ni'$key", "ni'"))
            }
        }
    }
}

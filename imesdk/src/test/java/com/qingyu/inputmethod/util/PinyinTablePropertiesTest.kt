package com.qingyu.inputmethod.util

import android.view.KeyEvent
import com.qingyu.inputmethod.data.InputKey
import com.qingyu.inputmethod.data.KeyRecordStack
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test

class PinyinTablePropertiesTest {
    // Baseline is SHA-256 of the old effective entries, sorted by code, joined by LF.
    // A digest keeps all within-code ordering under test without duplicating the tables.
    private fun verify(table: PinyinTable, alphabet: String, depth: Int, digest: String): List<PinyinChoice> {
        val rows = sortedMapOf<String, String>()
        val all = mutableListOf<PinyinChoice>()
        fun visit(code: String, shorter: List<PinyinChoice>) {
            val choices = table.prefixes(code)
            val exact = choices.takeWhile { it.keys == code }
            assertEquals(shorter, choices.drop(exact.size))
            if (exact.isNotEmpty()) {
                rows[code] = exact.joinToString(",") { it.reading }
                all += exact
            }
            if (code.length < depth) for (letter in alphabet) visit(code + letter, choices)
        }
        visit("", emptyList())
        val bytes = rows.entries.joinToString("\n") { "${it.key}=${it.value}" }.toByteArray()
        assertEquals(digest, MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        for ((sound, aliases) in all.groupBy { it.reading }) {
            assertEquals(aliases.minOf { it.keys }, table.canonicalCode(sound))
        }
        for (invalid in listOf(null, "", "!", "0", "ab", " ")) {
            assertTrue(table.prefixes(invalid).isEmpty())
            assertEquals("", table.canonicalCode(invalid))
        }
        return all
    }

    @Test fun everyT9PrefixThroughSixKeysPreservesOrderAndEncoding() {
        val all = verify(T9PinYinUtils.table, "ADGJMPTW", 6,
            "bed3fb37539be94e84a29ce2e78b716076f75f11d72782d805d6479d5fbe27ff")
        assertEquals(437, all.size)
        for (choice in all) assertEquals(choice.keys, T9PinYinUtils.encode(choice.reading))
        roundTrips(all)
    }

    @Test fun everyLs17PrefixAgreesWithPrismRulesIncludingBothAliases() {
        val all = verify(LX17PinYinUtils.table, "HSZBXMLDYWJNCQGFT", 2,
            "8c3befbf60b98d6c0e78296f972b970134069cf4a1e9c2d28889e2cf53e4ae18")
        val schema = File("src/main/assets/rime/build/double_pinyin_ls17.schema.yaml").readText()
        val pairs = Regex("""derive/\^([a-z]+)\$/([A-Z]{2})/""").findAll(schema)
            .map { PinyinChoice(it.groupValues[1], it.groupValues[2]) }.toSet()
        assertEquals(pairs, all.filter { it.keys.length == 2 }.toSet())
        assertEquals(setOf("XG", "XQ"), all.filter { it.reading == "xun" }.map { it.keys }.toSet())
        roundTrips(all)
    }

    private fun KeyRecordStack.type(keys: String) {
        for (c in keys) assertTrue(pushKey(KeyEvent.KEYCODE_A + (c - 'A'), c.code) { fail() })
    }

    private fun KeyRecordStack.snapshot() = buildList { forEachReversed { add(it) } }

    private fun roundTrips(all: List<PinyinChoice>) {
        for (choice in all) for (suffix in listOf("", "A", choice.keys)) {
            val stack = KeyRecordStack()
            val original = choice.keys + suffix
            stack.type(original)
            val before = stack.snapshot()
            assertFalse(stack.select(choice) { _, _, _ -> false })
            assertEquals(before, stack.snapshot())
            var raw = original
            fun replace(start: Int, length: Int, text: String): Boolean {
                assertEquals(0, start)
                raw = raw.replaceRange(start, start + length, text)
                return true
            }
            assertTrue(stack.select(choice, ::replace))
            assertEquals("${choice.reading}'$suffix", raw)
            val selected = stack.snapshot()
            assertTrue(stack.undoSelection { _, _, _ -> false })
            assertEquals(selected, stack.snapshot())
            assertTrue(stack.undoSelection(::replace))
            assertEquals(original, raw)
            assertEquals(original, stack.snapshot().asReversed().joinToString("") { (it as InputKey.T9Key).keyChar.toString() })
            assertFalse(stack.undoSelection { _, _, _ -> error("unexpected second undo") })
        }
    }

    @Test fun unmatchedEmptyAndConsumedKeysCannotCreateAnUndoRecord() {
        for (size in 0..8) {
            val stack = KeyRecordStack()
            stack.type("A".repeat(size))
            stack.forEachReversed { (it as InputKey.T9Key).consumed = true }
            val before = stack.snapshot()
            for (choice in listOf(null, PinyinChoice("", "A"), PinyinChoice("a", ""),
                    PinyinChoice("a", "A"), PinyinChoice("g", "G"))) {
                assertFalse(stack.select(choice) { _, _, _ -> error("unexpected replacement") })
                assertEquals(before, stack.snapshot())
            }
        }
    }

    @Test fun aSeparatorIgnoredByRimeDoesNotShiftFollowingReplacements() {
        for (first in LX17PinYinUtils.table.prefixes("XQ")) {
            val stack = KeyRecordStack()
            stack.type(first.keys)
            assertTrue(stack.select(first) { _, _, _ -> true })
            assertFalse(stack.pushKey(KeyEvent.KEYCODE_APOSTROPHE, 39) { fail() })
            stack.type("NJ")
            assertTrue(stack.select(PinyinChoice("ni", "NJ")) { start, length, _ ->
                assertEquals(first.reading.length + 1, start)
                assertEquals(2, length)
                true
            })
        }
    }

    @Test fun nestedChoicesUndoInActionOrderEvenWhenTheyWereSelectedRightToLeft() {
        val choices = listOf(PinyinChoice("xun", "XQ"), PinyinChoice("ni", "NJ"), PinyinChoice("hao", "HB"))
        for (first in choices) for (second in choices) {
            if (first == second) continue
            val stack = KeyRecordStack()
            var raw = first.keys + second.keys
            stack.type(raw)
            fun replace(start: Int, length: Int, text: String): Boolean {
                raw = raw.replaceRange(start, start + length, text)
                return true
            }
            assertTrue(stack.select(second, ::replace))
            val once = raw
            assertTrue(stack.select(first, ::replace))
            assertTrue(stack.undoSelection(::replace))
            assertEquals(once, raw)
            assertTrue(stack.undoSelection(::replace))
            assertEquals(first.keys + second.keys, raw)
        }
    }
}

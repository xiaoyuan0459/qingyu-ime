package com.qingyu.inputmethod

import com.qingyu.inputmethod.core.Candidate
import com.qingyu.inputmethod.util.T9PinYinUtils
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class SpellingMatcherPropertiesTest {
    private val gate = FuzzySpellingGate
    private val groupSets = (0..15).map { mask ->
        gate.allGroups.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet()
    }

    @Test fun eachRewriteConsumesExactlyThePreviousRound() {
        for (sound in gate.completeSyllables) for (groups in groupSets) {
            var expected = setOf(sound)
            for ((group, rules) in gate.rewrites) if (group in groups) {
                for ((pattern, replacement) in rules) {
                    expected = expected + expected.map { pattern.replace(it, replacement) }
                }
            }
            assertEquals(expected, gate.forms(sound, groups))
        }
    }

    /** Reference enumerates whole strings, without offsets, shared caches or in-place updates. */
    private fun language(
        reading: List<String>, groups: Set<String>, encoder: FuzzySpellingGate.Encoder, correct: Boolean,
    ): Set<Pair<String, Boolean>> {
        var words = setOf("" to false)
        for (sound in reading) {
            val sources = gate.baseForms(sound).toSet() + gate.forms(sound, groups)
            val edges = buildSet {
                for (source in sources) {
                    for (form in listOf(source) + gate.abbreviationPrefixes(source)) {
                        add(encoder.encode(form) to false)
                    }
                    if (correct) for (variant in SpellingCorrectionGate.variants[source].orEmpty()) {
                        add(encoder.encode(variant) to true)
                    }
                }
            }
            words = words.flatMap { (prefix, used) ->
                edges.map { (tail, edited) -> prefix + tail to (used || edited) }
            }.toSet()
        }
        return words
    }

    @Test fun reachabilityAgreesWithEnumeratedSpellingsIncludingAmbiguousPaths() {
        val encoders = listOf(FuzzySpellingGate.Encoder { it }, FuzzySpellingGate.Encoder(T9PinYinUtils::encode))
        val schema = File("src/main/assets/rime/build/pinyin.schema.yaml").readText()
        try {
            SpellingCorrectionGate.loadFrom("""
                # >>> 相邻键纠错表
                - "correct/^ni$/mi/"
                - "correct/^ai$/aj/"
                - "correct/^zhong$/xhong/"
            """.trimIndent())
            for (reading in listOf(listOf("ni"), listOf("ni", "ai"), listOf("zhong", "ni"),
                    listOf("ai", "ai", "ni"), listOf("ju", "nve"))) for (encode in encoders) {
                val exact = language(reading, emptySet(), encode, false)
                val full = language(reading, gate.allGroups, encode, true)
                for (groups in groupSets) {
                    val enabled = language(reading, groups, encode, false)
                    for (keys in full.map { it.first }.toSet() + setOf("", "!", "z", "xxxxxxx")) {
                        val matcher = SpellingMatcher(keys, groups, encode)
                        assertEquals(keys to false in exact, matcher.exact(reading))
                        assertEquals(keys to false in enabled, matcher.enabled(reading))
                        assertEquals(keys to false in full, matcher.anyGroup(reading))
                        assertEquals(keys to true in full, matcher.usesCorrection(reading))
                        assertEquals(full.any { it.first == keys }, matcher.covers(reading.joinToString("'")))
                    }
                }
            }
        } finally {
            SpellingCorrectionGate.loadFrom(schema)
        }
    }

    @Test fun stablePartitionNeverChangesIdentityOrDemotesNativeRecovery() {
        SpellingCorrectionGate.loadFrom(File("src/main/assets/rime/build/pinyin.schema.yaml").readText())
        val random = Random(1212)
        repeat(256) {
            val page = List(random.nextInt(1, 61)) { i ->
                Candidate(listOf("yuan'lai", "hua'li", "").random(random), "字").apply {
                    engineIndex = 30 + i
                    isSpellingCorrection = random.nextBoolean()
                }
            }
            val ordered = CandidateSpellingRanker.reorder(page, "yuanl", emptySet()) { it }
            val expected = if (page.none { it.comment == "yuan'lai" }) page else {
                page.sortedBy { it.comment == "hua'li" && !it.isSpellingCorrection }
            }
            assertEquals(expected.map { it.engineIndex }, ordered.map { it.engineIndex })
            ordered.forEach { org.junit.Assert.assertSame(it, page[it.engineIndex - 30]) }
        }
    }
}

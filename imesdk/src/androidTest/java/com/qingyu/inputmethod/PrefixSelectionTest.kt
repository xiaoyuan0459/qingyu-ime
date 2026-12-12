package com.qingyu.inputmethod

import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import com.qingyu.imemodule.application.Launcher
import com.qingyu.imemodule.data.rime.RimePackManager
import com.qingyu.inputmethod.core.Kernel
import com.qingyu.inputmethod.core.RimeSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercise the real Kotlin stack and Rime session with synthetic keys in the test APK. */
class PrefixSelectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun isolated(run: () -> Unit) {
        val context = instrumentation.targetContext
        withIsolatedRimeUserDictionary(context) {
            RimePackManager.ensureBuiltinInstalled(context).getOrThrow()
            instrumentation.runOnMainSync { Launcher.instance.initData(context) }
            val deadline = SystemClock.elapsedRealtime() + 60_000
            while (!RimeSession.isRunning && SystemClock.elapsedRealtime() < deadline) Thread.sleep(50)
            assertTrue(RimeSession.isRunning)
            RimeSession.setPersonalizedLearningEnabled(false)
            run()
            RimeEngine.reset()
        }
    }

    private fun type(keys: String) {
        RimeEngine.reset()
        for (key in keys) RimeEngine.onNormalKey(KeyEvent(
            0L, 0L, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_A + (key - 'A'), 0, KeyEvent.META_SHIFT_ON
        ))
    }

    @Test fun eitherAliasCanBeSelectedAndUndone() = isolated {
        assertTrue(Kernel.initImeSchema("double_pinyin_ls17"))
        for (keys in listOf("XG", "XQ")) {
            type(keys)
            val index = RimeEngine.getPrefixs().indexOf("xun")
            assertTrue(index >= 0)
            RimeEngine.selectPinyin(index)
            assertTrue("selection must replace both physical keys", RimeSession.compositionText.startsWith("xun"))
            RimeEngine.onDeleteKey()
            assertEquals(keys, RimeSession.compositionText)
        }
    }

    @Test fun stalePositionsLeaveCompositionAlone() = isolated {
        for (schema in listOf("t9_pinyin", "double_pinyin_ls17")) {
            assertTrue(Kernel.initImeSchema(schema))
            type(if (schema == "t9_pinyin") "MG" else "NJ")
            val before = RimeSession.compositionText
            for (index in listOf(-1, RimeEngine.getPrefixs().size, Int.MAX_VALUE)) {
                RimeEngine.selectPinyin(index)
                assertEquals(before, RimeSession.compositionText)
            }
            RimeEngine.onDeleteKey()
            assertEquals(before.dropLast(1), RimeSession.compositionText)
        }
    }

    @Test fun prefixRoundTrip() = isolated {
        for ((schema, cases) in listOf(
            "t9_pinyin" to listOf("MG" to "ni", "GAM" to "hao", "WGMMG" to "zhong"),
            "double_pinyin_ls17" to listOf("NJ" to "ni", "HB" to "hao", "ZT" to "zhong")
        )) {
            assertTrue(Kernel.initImeSchema(schema))
            val durations = mutableListOf<Long>()
            repeat(12) { round ->
                for ((keys, reading) in cases) {
                    type(keys)
                    val index = RimeEngine.getPrefixs().indexOf(reading)
                    assertTrue(index >= 0)
                    val start = SystemClock.elapsedRealtimeNanos()
                    RimeEngine.selectPinyin(index)
                    val selected = RimeSession.compositionText
                    RimeEngine.onDeleteKey()
                    val elapsed = SystemClock.elapsedRealtimeNanos() - start
                    assertTrue(selected.startsWith(reading))
                    assertEquals(keys, RimeSession.compositionText)
                    if (round >= 2) durations += elapsed
                }
            }
            durations.sort()
            Log.i("PrefixTiming", "schema=$schema n=${durations.size} medianNs=${durations[15]} p95Ns=${durations[28]}")
        }
    }
}

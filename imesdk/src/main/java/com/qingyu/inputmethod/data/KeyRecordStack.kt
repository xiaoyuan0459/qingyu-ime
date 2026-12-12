package com.qingyu.inputmethod.data

import android.view.KeyEvent
import com.qingyu.inputmethod.util.PinyinChoice

internal class KeyRecordStack {
    private val keyRecords = ArrayList<InputKey>(20)

    fun pop(): InputKey? = keyRecords.removeLastOrNull()

    fun clear() = keyRecords.clear()

    fun isEmpty() = keyRecords.isEmpty()

    fun forEachReversed(action: (InputKey) -> Unit) {
        for (i in keyRecords.indices.reversed()) {
            action(keyRecords[i])
        }
    }

    fun pushKey(keyCode: Int, keyChar: Int, dropLeadingSeparator: () -> Unit): Boolean {
        val lastKey = keyRecords.lastOrNull()
        if (lastKey is InputKey.Apostrophe && keyRecords.size == 1) {
            dropLeadingSeparator()
        } else if (keyCode == KeyEvent.KEYCODE_APOSTROPHE) {
            // 连续分词没有意义
            if (lastKey is InputKey.Apostrophe) return false
            // 选择拼音之后分词没有意义，但是需要把分词操作入栈
            if (lastKey is InputKey.SelectPinyinAction) {
                keyRecords.add(InputKey.Apostrophe(true))
                return false
            }
        }
        // 选择拼音只是记录其是不是最后一个操作，如果不是在选择之后立即删除，则不需记录
        if (lastKey is InputKey.SelectPinyinAction) {
            keyRecords.removeLastOrNull()
        }
        when (keyCode) {
            KeyEvent.KEYCODE_APOSTROPHE -> {
                keyRecords.add(InputKey.Apostrophe())
            }
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {
                if (keyChar in 'A'.code..'Z'.code) {
                    keyRecords.add(InputKey.T9Key(keyChar))
                } else {
                    keyRecords.add(InputKey.DefaultAction)
                }
            } else -> {
                keyRecords.add(InputKey.DefaultAction)
            }
        }
        return true
    }

    /** 先确认引擎接受替换，再改栈。过期前缀、空码或替换失败均不产生撤销记录。 */
    fun select(choice: PinyinChoice?, replace: (Int, Int, String) -> Boolean): Boolean {
        if (choice == null || choice.keys.isEmpty() || choice.reading.isEmpty()) return false
        val keys = choice.keys
        var position = 0
        for (i in 0..keyRecords.size - keys.length) {
            val matches = keys.indices.all { j ->
                val key = keyRecords[i + j]
                key is InputKey.T9Key && !key.consumed && key.keyChar == keys[j]
            }
            if (matches) {
                val selected = InputKey.PinyinKey(choice, position)
                if (!replace(position, keys.length, selected.text)) return false
                keyRecords.subList(i, i + keys.length).clear()
                keyRecords.add(i, selected)
                keyRecords.add(InputKey.SelectPinyinAction(selected))
                return true
            }
            position += when (val key = keyRecords[i]) {
                is InputKey.T9Key -> 1
                is InputKey.Apostrophe -> if (key.dummy) 0 else 1
                is InputKey.PinyinKey -> key.text.length
                else -> 0
            }
        }
        return false
    }

    fun pushCandidateSelectAction() {
        if (keyRecords.lastOrNull() is InputKey.SelectPinyinAction) {
            keyRecords.removeLastOrNull()
        }
        keyRecords.add(InputKey.DefaultAction)
    }

    /** 返回 true 表示退格属于选音，替换被拒绝时保留原栈，不能再发一次普通退格。 */
    fun undoSelection(replace: (Int, Int, String) -> Boolean): Boolean {
        val last = keyRecords.lastOrNull()
        val index = when (last) {
            is InputKey.PinyinKey -> keyRecords.lastIndex
            is InputKey.SelectPinyinAction -> keyRecords.indexOf(last.selected)
            else -> return false
        }
        val selected = keyRecords.getOrNull(index) as? InputKey.PinyinKey ?: return false
        val keys = selected.choice.keys
        // 部分确认后 Rime 可能已经移除分隔符，沿用原有的短一位重试。
        val length = selected.text.length
        if (replace(selected.position, length, keys) || replace(selected.position, length - 1, keys)) {
            if (last is InputKey.SelectPinyinAction) keyRecords.removeAt(keyRecords.lastIndex)
            keyRecords.removeAt(index)
            keyRecords.addAll(index, keys.map { InputKey.T9Key(it) })
        }
        return true
    }
}

internal sealed interface InputKey {
    class Apostrophe(val dummy: Boolean = false) : InputKey
    object DefaultAction : InputKey
    class SelectPinyinAction(val selected: PinyinKey) : InputKey
    class T9Key(val keyChar: Char, var consumed: Boolean = false) : InputKey {
        constructor(keyCode: Int) : this(keyCode.toChar())
    }
    class PinyinKey(val choice: PinyinChoice, val position: Int) : InputKey {
        val text = "${choice.reading}'"
    }
}

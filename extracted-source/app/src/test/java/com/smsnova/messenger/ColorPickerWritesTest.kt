package com.smsnova.messenger

import com.smsnova.messenger.ui.designsystem.NovaColorPickerState
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorPickerWritesTest {
    @Test
    fun draggingNeverWritesSettings() {
        val writes = mutableListOf<Long>()
        val state = NovaColorPickerState(0xFF112233)
        state.onApply = { writes += it }
        repeat(20) { i ->
            state.updateSquare(i * 3f, i * 5f, 200f, 200f)
            state.updateHue(i * 10f, 300f)
            state.updateAlpha(i * 4f, 300f)
            state.endDrag()
        }
        assertEquals(0, writes.size)
        assertEquals(0, state.writes)
    }

    @Test
    fun applyWritesExactlyOneSetting() {
        val writes = mutableListOf<Long>()
        val state = NovaColorPickerState(0xFF112233)
        state.onApply = { writes += it }
        state.updateSquare(120f, 40f, 200f, 200f)
        state.updateHue(90f, 300f)
        state.apply()
        assertEquals(1, writes.size)
        assertEquals(1, state.writes)
    }

    @Test
    fun hexRoundTrip() {
        val state = NovaColorPickerState(0xFF6D5BFF)
        assertEquals("#6D5BFF", state.hexText())
        assertEquals(true, state.setHex("#00FF00"))
        assertEquals("#00FF00", state.hexText())
    }
}

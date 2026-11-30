package io.github.icaromol.uvctvcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigTest {
    @Test
    fun parseSize() {
        assertEquals(1280 to 720, parseSize("1280x720"))
        listOf("1280x", "x720", "12345x1", "").forEach { assertNull(it, parseSize(it)) }
    }

    @Test
    fun accepts() {
        val config = Config(user = "u", password = "p")
        assertFalse(Config().accepts("", ""))
        assertFalse(config.accepts("x", "p"))
        assertFalse(config.accepts("u", "x"))
        assertTrue(config.accepts("u", "p"))
    }

    private fun sent(fps: Int): Int {
        val intervalMs = 100L
        var nextAt = 0L
        var count = 0
        var k = 0
        while (true) {
            val t = k * 1000L / fps + (if (k % 2 == 1) 3 else -3)
            k++
            if (t < 0) continue
            if (t >= 10_000) break
            if (t < nextAt) continue
            nextAt = nextSendAt(nextAt, t, intervalMs)
            count++
        }
        return count
    }

    @Test
    fun pacingHolds10FpsFrom30FpsSource() = assertTrue(sent(30) in 98..101)

    @Test
    fun pacingHolds10FpsFrom15FpsSource() = assertTrue(sent(15) in 98..101)
}

package net.umnia.dualtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class RetryTest {
    private val waited = mutableListOf<Long>()
    private var calls = 0

    private fun run(failures: Int, again: Boolean = true): String =
        retrying(listOf(1L, 2L, 3L), { again }, { waited += it }) {
            if (++calls <= failures) throw IOException("refused")
            "done"
        }

    private fun refused(call: () -> Unit): Boolean =
        try {
            call()
            false
        } catch (e: IOException) {
            true
        }

    @Test
    fun answersAfterRefusals() {
        assertEquals("done", run(failures = 2))
        assertEquals(listOf(1L, 2L), waited)
    }

    @Test
    fun givesUpAfterTheLastWait() {
        assertTrue(refused { run(failures = 10) })
        assertEquals(4, calls)
    }

    @Test
    fun otherFailuresAreNotRetried() {
        assertTrue(refused { run(failures = 1, again = false) })
        assertEquals(1, calls)
    }
}

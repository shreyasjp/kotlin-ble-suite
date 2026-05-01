package io.github.shreyasjp.blesuite.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SanityTest {
    @Test
    fun `test infrastructure is wired`() {
        assertEquals(2, 1 + 1)
    }
}

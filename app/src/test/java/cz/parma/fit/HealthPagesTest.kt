package cz.parma.fit

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthPagesTest {
    @Test fun followsEvenEmptyPages() = runBlocking {
        val values = healthPages { token ->
            when (token) {
                null -> listOf(1) to "a"
                "a" -> emptyList<Int>() to "b"
                else -> listOf(2) to null
            }
        }
        assertEquals(listOf(1,2), values)
    }

    @Test(expected = IllegalStateException::class)
    fun repeatedPageDoesNotReturnPartialData() {
        runBlocking { healthPages { listOf(1) to "a" } }
    }
}

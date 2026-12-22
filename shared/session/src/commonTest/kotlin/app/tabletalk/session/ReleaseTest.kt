package app.tabletalk.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class ReleaseTest {
    @Test
    fun `every step runs and the first failure is rethrown`() {
        val ran = mutableListOf<Int>()
        val first = IllegalStateException("first")

        val thrown =
            assertFailsWith<IllegalStateException> {
                releaseAll(
                    {
                        ran += 1
                        throw first
                    },
                    {
                        ran += 2
                        throw IllegalArgumentException("second")
                    },
                    { ran += 3 },
                )
            }

        assertSame(first, thrown)
        assertEquals(listOf(1, 2, 3), ran)
    }

    @Test
    fun `a fatal error wins over an earlier ordinary failure`() {
        val fatal = AssertionError("fatal")

        val thrown =
            assertFailsWith<AssertionError> {
                releaseAll({ throw IllegalStateException("ordinary") }, { throw fatal })
            }

        assertSame(fatal, thrown)
    }

    @Test
    fun `the first fatal error is kept over a later one`() {
        val fatal = AssertionError("first")

        val thrown =
            assertFailsWith<AssertionError> {
                releaseAll({ throw fatal }, { throw AssertionError("second") }, { })
            }

        assertSame(fatal, thrown)
    }

    @Test
    fun `nothing is thrown when every step succeeds`() {
        var count = 0

        releaseAll({ count++ }, { count++ })

        assertEquals(2, count)
    }
}

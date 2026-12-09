package app.babilon

import app.babilon.srs.Fsrs
import app.babilon.srs.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsTest {
    private val fsrs = Fsrs()
    private val day = Fsrs.DAY_MS
    private val t0 = 1_700_000_000_000L

    @Test
    fun `new card intervals follow the default initial stabilities`() {
        assertEquals(t0 + Fsrs.AGAIN_DELAY_MS, fsrs.review(null, Rating.AGAIN, t0).due)
        assertEquals(t0 + 1 * day, fsrs.review(null, Rating.HARD, t0).due)
        assertEquals(t0 + 3 * day, fsrs.review(null, Rating.GOOD, t0).due)
        assertEquals(t0 + 16 * day, fsrs.review(null, Rating.EASY, t0).due)
    }

    @Test
    fun `answering good on time keeps growing the interval`() {
        var state = fsrs.review(null, Rating.GOOD, t0)
        var lastInterval = 0L
        repeat(5) {
            val now = state.due
            state = fsrs.review(state, Rating.GOOD, now)
            val interval = state.due - now
            assertTrue("interval should grow: $interval > $lastInterval", interval > lastInterval)
            lastInterval = interval
        }
        assertEquals(6, state.reps)
        assertTrue(state.difficulty in 1.0..10.0)
    }

    @Test
    fun `forgetting lowers stability and counts a lapse`() {
        var state = fsrs.review(null, Rating.GOOD, t0)
        state = fsrs.review(state, Rating.GOOD, state.due)
        val before = state.stability
        val forgot = fsrs.review(state, Rating.AGAIN, state.due)
        assertTrue(forgot.stability < before)
        assertEquals(1, forgot.lapses)
        assertEquals(state.due + Fsrs.AGAIN_DELAY_MS, forgot.due)
        assertTrue(forgot.difficulty > state.difficulty)
    }

    @Test
    fun `retrievability is the target retention after one stability`() {
        assertEquals(0.9, fsrs.retrievability(10.0, 10.0), 1e-9)
        assertEquals(10, fsrs.intervalDays(10.0))
    }

    @Test
    fun `same day review after again is scheduled from short term stability`() {
        val first = fsrs.review(null, Rating.AGAIN, t0)
        val again = fsrs.review(first, Rating.GOOD, first.due)
        assertTrue(again.due - first.due >= day)
    }

    @Test
    fun `interval labels`() {
        assertEquals("1 min", Fsrs.formatInterval(60_000))
        assertEquals("3 d", Fsrs.formatInterval(3 * day))
        assertEquals("2 m", Fsrs.formatInterval(65 * day))
    }
}

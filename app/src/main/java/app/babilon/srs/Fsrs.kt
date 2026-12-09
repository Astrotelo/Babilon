package app.babilon.srs

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

enum class Rating(val value: Int, val label: String) {
    AGAIN(1, "Otra vez"), HARD(2, "Difícil"), GOOD(3, "Bien"), EASY(4, "Fácil");
}

/** The scheduling state of one card. Times are epoch milliseconds. */
data class MemoryState(
    val stability: Double,
    val difficulty: Double,
    val reps: Int,
    val lapses: Int,
    val lastReview: Long,
    val due: Long,
)

/**
 * FSRS-5 with its published default parameters.
 * A card reviewed with "Otra vez" comes back within the same session (a few minutes);
 * any other answer schedules it in whole days, targeting [desiredRetention].
 */
class Fsrs(
    private val w: DoubleArray = DEFAULT_WEIGHTS,
    private val desiredRetention: Double = 0.9,
    private val maxIntervalDays: Long = 36500,
) {
    fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1 + FACTOR * elapsedDays / stability).pow(DECAY)

    fun intervalDays(stability: Double): Long {
        val raw = stability / FACTOR * (desiredRetention.pow(1 / DECAY) - 1)
        return raw.roundToLong().coerceIn(1, maxIntervalDays)
    }

    fun review(state: MemoryState?, rating: Rating, now: Long): MemoryState {
        val g = rating.value
        if (state == null || state.reps == 0) {
            val s = initStability(g)
            val d = initDifficulty(g)
            return MemoryState(s, d, reps = 1, lapses = 0, lastReview = now, due = dueAfter(now, rating, s))
        }
        val elapsedDays = max(0.0, (now - state.lastReview) / DAY_MS.toDouble())
        val d = nextDifficulty(state.difficulty, g)
        val s = when {
            elapsedDays < 1.0 -> shortTermStability(state.stability, g)
            rating == Rating.AGAIN ->
                forgetStability(state.difficulty, state.stability, retrievability(elapsedDays, state.stability))
            else -> recallStability(state.difficulty, state.stability, retrievability(elapsedDays, state.stability), rating)
        }
        return MemoryState(
            stability = s,
            difficulty = d,
            reps = state.reps + 1,
            lapses = state.lapses + if (rating == Rating.AGAIN) 1 else 0,
            lastReview = now,
            due = dueAfter(now, rating, s),
        )
    }

    /** What each answer would schedule, for the labels under the rating buttons. */
    fun preview(state: MemoryState?, now: Long): Map<Rating, Long> =
        Rating.entries.associateWith { review(state, it, now).due - now }

    private fun dueAfter(now: Long, rating: Rating, stability: Double): Long =
        if (rating == Rating.AGAIN) now + AGAIN_DELAY_MS else now + intervalDays(stability) * DAY_MS

    private fun initStability(g: Int) = max(w[g - 1], 0.1)

    private fun initDifficulty(g: Int) = (w[4] - exp(w[5] * (g - 1)) + 1).coerceIn(1.0, 10.0)

    private fun nextDifficulty(d: Double, g: Int): Double {
        val delta = -w[6] * (g - 3)
        val damped = d + delta * (10 - d) / 9
        val reverted = w[7] * initDifficulty(4) + (1 - w[7]) * damped
        return reverted.coerceIn(1.0, 10.0)
    }

    private fun recallStability(d: Double, s: Double, r: Double, rating: Rating): Double {
        val hardPenalty = if (rating == Rating.HARD) w[15] else 1.0
        val easyBonus = if (rating == Rating.EASY) w[16] else 1.0
        return s * (1 + exp(w[8]) * (11 - d) * s.pow(-w[9]) * (exp(w[10] * (1 - r)) - 1) * hardPenalty * easyBonus)
    }

    private fun forgetStability(d: Double, s: Double, r: Double): Double {
        val next = w[11] * d.pow(-w[12]) * ((s + 1).pow(w[13]) - 1) * exp(w[14] * (1 - r))
        return min(next, s).coerceAtLeast(0.1)
    }

    private fun shortTermStability(s: Double, g: Int): Double =
        (s * exp(w[17] * (g - 3 + w[18]))).coerceAtLeast(0.1)

    companion object {
        const val DAY_MS = 86_400_000L
        const val AGAIN_DELAY_MS = 60_000L
        private const val DECAY = -0.5
        private const val FACTOR = 19.0 / 81.0

        val DEFAULT_WEIGHTS = doubleArrayOf(
            0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575,
            0.1192, 1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621,
        )

        fun formatInterval(ms: Long): String = when {
            ms < 3_600_000L -> "${max(1, ms / 60_000)} min"
            ms < DAY_MS -> "${ms / 3_600_000} h"
            ms < 30 * DAY_MS -> "${ms / DAY_MS} d"
            ms < 365 * DAY_MS -> "${ms / (30 * DAY_MS)} m"
            else -> "%.1f a".format(ms / (365.0 * DAY_MS))
        }
    }
}

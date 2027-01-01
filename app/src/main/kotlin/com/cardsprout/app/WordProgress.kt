package com.cardsprout.app

import java.time.Duration
import java.time.Instant

const val FULLY_GROWN_LEVEL = 6

private val firstInterval = Duration.ofHours(4)

val reviewIntervals = listOf(
    Duration.ofHours(12),
    Duration.ofDays(1),
    Duration.ofDays(6),
    Duration.ofDays(12),
    Duration.ofDays(24),
    Duration.ofDays(48),
    Duration.ofDays(96),
    Duration.ofDays(180)
)

data class WordProgress(
    val growthLevel: Int = 0,
    val wasMissed: Boolean = false,
    val interval: Duration = Duration.ZERO,
    val nextReviewAt: Instant? = null
) {

    val isFullyGrown: Boolean
        get() = growthLevel >= FULLY_GROWN_LEVEL

    fun isReady(now: Instant): Boolean {
        if (nextReviewAt == null) {
            return true
        }
        return !now.isBefore(nextReviewAt)
    }

    fun hoursUntilReview(now: Instant): Int {
        if (nextReviewAt == null || isReady(now)) {
            return 0
        }
        val timeLeft = Duration.between(now, nextReviewAt)
        val fullHours = timeLeft.toHours()
        if (timeLeft > Duration.ofHours(fullHours)) {
            return fullHours.toInt() + 1
        }
        return fullHours.toInt()
    }

    fun isBehind(other: WordProgress): Boolean {
        if (growthLevel != other.growthLevel) {
            return growthLevel < other.growthLevel
        }
        if (nextReviewAt == null || other.nextReviewAt == null) {
            return nextReviewAt == null && other.nextReviewAt != null
        }
        return nextReviewAt.isBefore(other.nextReviewAt)
    }

    fun afterAnswer(score: Double, now: Instant): WordProgress {
        val answered = countAnswer(score)
        if (answered.growthLevel < FULLY_GROWN_LEVEL) {
            return answered
        }
        if (answered.growthLevel == FULLY_GROWN_LEVEL) {
            return answered.waitFor(firstInterval, now)
        }
        if (score == RIGHT_SCORE) {
            return answered.waitFor(answered.longerInterval(), now)
        }
        if (score == WRONG_SCORE) {
            return answered.waitFor(reviewIntervals.first(), now)
        }
        return answered.copy(interval = shorterInterval(), nextReviewAt = now.plus(firstInterval))
    }

    private fun countAnswer(score: Double): WordProgress {
        if (score == RIGHT_SCORE) {
            return copy(growthLevel = growthLevel + 1)
        }
        return copy(wasMissed = true)
    }

    private fun waitFor(newInterval: Duration, now: Instant): WordProgress {
        return copy(interval = newInterval, nextReviewAt = now.plus(newInterval))
    }

    private fun longerInterval(): Duration {
        val isFirstReview = growthLevel == FULLY_GROWN_LEVEL + 1
        if (isFirstReview && !wasMissed) {
            return Duration.ofDays(1)
        }

        val longerIntervals = reviewIntervals.filter { candidate -> candidate > interval }
        if (longerIntervals.isEmpty()) {
            return reviewIntervals.last()
        }
        return longerIntervals.first()
    }

    private fun shorterInterval(): Duration {
        val shorterIntervals = reviewIntervals.filter { candidate -> candidate < interval }
        if (shorterIntervals.isEmpty()) {
            return reviewIntervals.first()
        }
        return shorterIntervals.last()
    }
}

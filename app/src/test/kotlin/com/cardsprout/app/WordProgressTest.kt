package com.cardsprout.app

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordProgressTest {

    private val start = Instant.parse("2026-01-01T08:00:00Z")
    private val almostRight = 0.8

    @Test
    fun `a word stays ready until its sixth right answer`() {
        val progress = answerRight(WordProgress(), times = 5)

        assertEquals(5, progress.growthLevel)
        assertNull(progress.nextReviewAt)
        assertTrue(progress.isReady(start))
    }

    @Test
    fun `the time to the next review is rounded up to full hours`() {
        val waiting = WordProgress(FULLY_GROWN_LEVEL, nextReviewAt = start.plus(Duration.ofHours(4)))

        assertEquals(4, waiting.hoursUntilReview(start))
        assertEquals(4, waiting.hoursUntilReview(start.plusSeconds(1)))
        assertEquals(1, waiting.hoursUntilReview(start.plus(Duration.ofMinutes(239))))
        assertEquals(0, waiting.hoursUntilReview(start.plus(Duration.ofHours(4))))
        assertEquals(0, waiting.hoursUntilReview(start.plus(Duration.ofHours(9))))
        assertEquals(0, WordProgress().hoursUntilReview(start))
    }

    @Test
    fun `a review becomes ready exactly at its time`() {
        val progress = answerRight(WordProgress(), times = 6)
        val reviewTime = start.plus(Duration.ofHours(4))

        assertEquals(reviewTime, progress.nextReviewAt)
        assertFalse(progress.isReady(reviewTime.minusSeconds(1)))
        assertTrue(progress.isReady(reviewTime))
    }

    @Test
    fun `a word that was never missed waits longer each time, up to 180 days`() {
        val progress = answerRight(WordProgress(), times = 6)

        val expectedWaits = listOf(
            Duration.ofDays(1),
            Duration.ofDays(6),
            Duration.ofDays(12),
            Duration.ofDays(24),
            Duration.ofDays(48),
            Duration.ofDays(96),
            Duration.ofDays(180),
            Duration.ofDays(180)
        )
        assertEquals(expectedWaits, waitsAfterRightReviews(progress, expectedWaits.size))
    }

    @Test
    fun `a wrong or nearly right answer while growing keeps the growth`() {
        val progress = answerRight(WordProgress(), times = 3)

        for (score in listOf(WRONG_SCORE, almostRight)) {
            val afterMistake = progress.afterAnswer(score, start)
            assertEquals(3, afterMistake.growthLevel)
            assertNull(afterMistake.nextReviewAt)
        }
    }

    @Test
    fun `any mistake while learning adds a twelve hour step after the first four hours`() {
        for (score in listOf(WRONG_SCORE, almostRight)) {
            for (answersBeforeMistake in 0..5) {
                val beforeMistake = answerRight(WordProgress(), answersBeforeMistake)
                val afterMistake = beforeMistake.afterAnswer(score, start)
                val learned = answerRight(afterMistake, times = 6 - answersBeforeMistake)

                assertEquals(Duration.ofHours(4), waitAfter(start, learned))
                val expectedWaits = listOf(
                    Duration.ofHours(12),
                    Duration.ofDays(1),
                    Duration.ofDays(6),
                    Duration.ofDays(12)
                )
                assertEquals(expectedWaits, waitsAfterRightReviews(learned, expectedWaits.size))
            }
        }
    }

    @Test
    fun `missing the first review repeats the four hours and then waits twelve`() {
        val learned = answerRight(WordProgress(), times = 6)
        val missed = learned.afterAnswer(WRONG_SCORE, start)

        assertEquals(Duration.ofHours(4), waitAfter(start, missed))
        assertEquals(
            listOf(Duration.ofHours(12), Duration.ofDays(1)),
            waitsAfterRightReviews(missed, 2)
        )
    }

    @Test
    fun `missing a later review goes back to twelve hours`() {
        val waitingSixDays = answerRight(WordProgress(), times = 8)
        assertEquals(Duration.ofDays(6), waitAfter(start, waitingSixDays))

        val missed = waitingSixDays.afterAnswer(WRONG_SCORE, start)

        assertEquals(Duration.ofHours(12), waitAfter(start, missed))
        assertEquals(
            listOf(Duration.ofDays(1), Duration.ofDays(6), Duration.ofDays(12)),
            waitsAfterRightReviews(missed, 3)
        )
    }

    @Test
    fun `a nearly right review comes back in four hours and then repeats its wait`() {
        val waiting48Days = answerRight(WordProgress(), times = 11)
        assertEquals(Duration.ofDays(48), waitAfter(start, waiting48Days))

        val nearlyRight = waiting48Days.afterAnswer(almostRight, start)

        assertEquals(Duration.ofHours(4), waitAfter(start, nearlyRight))
        assertEquals(
            listOf(Duration.ofDays(48), Duration.ofDays(96)),
            waitsAfterRightReviews(nearlyRight, 2)
        )
    }

    @Test
    fun `a nearly right review never drops below the twelve hour step`() {
        val waitingTwelveHours = answerRight(WordProgress(), times = 8)
            .afterAnswer(WRONG_SCORE, start)
        val nearlyRight = waitingTwelveHours.afterAnswer(almostRight, start)

        assertEquals(Duration.ofHours(4), waitAfter(start, nearlyRight))
        assertEquals(listOf(Duration.ofDays(1)), waitsAfterRightReviews(nearlyRight, 1))
    }

    private fun answerRight(progress: WordProgress, times: Int): WordProgress {
        var current = progress
        repeat(times) {
            current = current.afterAnswer(RIGHT_SCORE, start)
        }
        return current
    }

    private fun waitsAfterRightReviews(progress: WordProgress, count: Int): List<Duration> {
        val waits = mutableListOf<Duration>()
        var current = progress
        repeat(count) {
            val reviewTime = checkNotNull(current.nextReviewAt)
            current = current.afterAnswer(RIGHT_SCORE, reviewTime)
            waits.add(waitAfter(reviewTime, current))
        }
        return waits
    }

    private fun waitAfter(answerTime: Instant, progress: WordProgress): Duration {
        return Duration.between(answerTime, progress.nextReviewAt)
    }
}
